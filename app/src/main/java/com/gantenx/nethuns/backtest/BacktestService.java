package com.gantenx.nethuns.backtest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportIds;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class BacktestService {

    private static final Gson GSON = new Gson();

    private final MarketData marketData;
    private final BacktestJobRepository jobs;
    private final ReportCatalog reports;
    private final StrategyService strategies;
    private final SymbolCatalog symbols;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BacktestService(MarketData marketData, BacktestJobRepository jobs, ReportCatalog reports,
            StrategyService strategies, SymbolCatalog symbols) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
        this.strategies = strategies;
        this.symbols = symbols;
    }

    public BacktestJob submit(BacktestRequest request) {
        if (request == null) {
            request = new BacktestRequest();
        }
        strategies.applyTo(request);
        BacktestRequest normalized = normalize(request);
        BacktestJob job = new BacktestJob();
        job.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        job.setStatus("QUEUED");
        job.setSymbol(normalized.getSymbol());
        job.setPeriod(normalized.getPeriod());
        job.setStartDate(normalized.getStartDate());
        job.setEndDate(normalized.getEndDate());
        job.setStrategy(strategyLabel(normalized));
        job.setParamsJson(GSON.toJson(normalized));
        long now = System.currentTimeMillis();
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobs.insert(job);
        executor.submit(new Runnable() {
            @Override
            public void run() {
                execute(job.getId(), normalized);
            }
        });
        return job;
    }

    public BacktestJob get(String id) {
        BacktestJob job = jobs.find(id);
        if (job == null) {
            throw new com.gantenx.nethuns.report.ReportNotFoundException("backtest job not found");
        }
        return job;
    }

    public java.util.List<BacktestJob> list() {
        return jobs.list();
    }

    void execute(String jobId, BacktestRequest request) {
        BacktestJob job = jobs.find(jobId);
        if (job == null) {
            return;
        }
        job.setStatus("RUNNING");
        job.setUpdatedAt(System.currentTimeMillis());
        jobs.update(job);
        try {
            Symbol symbol = symbols.requireMarketSymbol(request.getSymbol());
            Period period = symbols.requirePeriod(request.getSymbol(), request.getPeriod());
            long start = parseDate(request.getStartDate());
            long end = parseDate(request.getEndDate());
            Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, period, start, end);
            if (klineMap == null || klineMap.isEmpty()) {
                throw new IllegalStateException("no kline data for " + symbol);
            }
            ExecutorConfig config = ExecutorConfig.defaultConfig().setExportFilePrefix("strategy_result");
            if (request.getStopLossPct() != null && request.getStopLossPct() > 0) {
                config.setStopLossPercentage(request.getStopLossPct());
            }
            if (request.getTakeProfitPct() != null && request.getTakeProfitPct() > 0) {
                config.setTakeProfitPercentage(request.getTakeProfitPct());
            }
            CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
            TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, compiled.getStrategy(), config,
                    BrokerFactory.createBacktest(symbol, klineMap));
            for (Map.Entry<String, Map<Long, Double>> indicator : compiled.getChartIndicators().entrySet()) {
                tradeExecutor.addIndicator(indicator.getKey(), indicator.getValue());
            }
            tradeExecutor.setReportMeta(reportMeta(request, period, compiled));
            TradeExecutor.processAndExport(tradeExecutor);
            reports.syncFromDisk();
            String relativeId = tradeExecutor.getLastRelativeReportId();
            job.setReportId(relativeId == null ? null : ReportIds.encode(relativeId));
            job.setStatus("SUCCEEDED");
            job.setError(null);
        } catch (Exception e) {
            log.error("Backtest job {} failed", jobId, e);
            job.setStatus("FAILED");
            job.setError(e.getMessage());
        }
        job.setUpdatedAt(System.currentTimeMillis());
        jobs.update(job);
    }

    private BacktestRequest normalize(BacktestRequest request) {
        if (request == null) {
            request = new BacktestRequest();
        }
        if (request.getSymbol() == null || request.getSymbol().trim().isEmpty()) {
            request.setSymbol("QQQUSD");
        }
        if (request.getStartDate() == null || request.getStartDate().trim().isEmpty()) {
            request.setStartDate("20240101");
        }
        if (request.getEndDate() == null || request.getEndDate().trim().isEmpty()) {
            request.setEndDate("20241001");
        }
        if (request.getPeriod() == null || request.getPeriod().trim().isEmpty()) {
            request.setPeriod("1d");
        }
        if (request.getStrategy() == null || request.getStrategy().trim().isEmpty()) {
            request.setStrategy(request.hasRuleSpec() ? "RULES" : "RSI");
        }
        if (!request.hasRuleSpec() && !"RSI".equalsIgnoreCase(request.getStrategy())
                && !"RULES".equalsIgnoreCase(request.getStrategy())
                && (request.getStrategyName() == null || request.getStrategyName().trim().isEmpty())) {
            throw new IllegalArgumentException("unsupported strategy: " + request.getStrategy());
        }
        if (request.getRsiBuy() == null) {
            request.setRsiBuy(30.0);
        }
        if (request.getRsiSell() == null) {
            request.setRsiSell(70.0);
        }
        if (request.getRsiPeriod() == null) {
            request.setRsiPeriod(Constants.RSI_PERIOD);
        }
        if (request.hasRuleSpec()) {
            request.setStrategy(strategyLabel(request));
        }
        request.setSymbol(symbols.require(request.getSymbol()).getSymbol());
        symbols.requirePeriod(request.getSymbol(), request.getPeriod());
        request.setPeriod(Period.fromDesc(request.getPeriod()).getDesc());
        parseDate(request.getStartDate());
        parseDate(request.getEndDate());
        return request;
    }

    static Map<String, Object> reportMeta(BacktestRequest request, Period period, CompiledStrategy compiled) {
        Map<String, Object> meta = new LinkedHashMap<String, Object>();
        meta.put("strategy", compiled.getName());
        meta.put("period", period.getDesc());
        Map<String, Object> params = new LinkedHashMap<String, Object>(compiled.getParams());
        if (request.getStrategyId() != null && !request.getStrategyId().trim().isEmpty()) {
            params.put("strategyId", request.getStrategyId());
        }
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            params.put("strategyName", request.getStrategyName());
        }
        meta.put("params", params);
        return meta;
    }

    private static String strategyLabel(BacktestRequest request) {
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            return request.getStrategyName().trim();
        }
        return request.hasRuleSpec() ? "RULES" : "RSI";
    }

    public static long parseDate(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("date is required");
        }
        String value = raw.trim().replace("-", "");
        if (value.length() != 8) {
            throw new IllegalArgumentException("date must be yyyyMMdd or yyyy-MM-dd");
        }
        return DateUtils.getTimestamp(value);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
