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
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.TradeExecutor;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportIds;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.ListedSymbol;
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
    private final FeeTemplateService fees;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BacktestService(MarketData marketData, BacktestJobRepository jobs, ReportCatalog reports,
            StrategyService strategies, SymbolCatalog symbols, FeeTemplateService fees) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
        this.strategies = strategies;
        this.symbols = symbols;
        this.fees = fees;
    }

    public BacktestJob submit(BacktestRequest request) {
        if (request == null) {
            request = new BacktestRequest();
        }
        Double requestedAddPct = request.getAddPct();
        strategies.applyTo(request);
        if (requestedAddPct != null) {
            request.setAddPct(requestedAddPct);
        }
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
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
            TradingConfig trading = tradingConfig(request);
            TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, compiled.getStrategy(), config,
                    BrokerFactory.createBacktest(symbol, klineMap, trading));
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
        ListedSymbol listed = symbols.require(request.getSymbol());
        request.setSymbol(listed.getSymbol());
        symbols.requirePeriod(request.getSymbol(), request.getPeriod());
        request.setPeriod(Period.fromDesc(request.getPeriod()).getDesc());
        parseDate(request.getStartDate());
        parseDate(request.getEndDate());
        if (request.getInitialBalance() == null) {
            request.setInitialBalance(FeeTemplateService.DEFAULT_INITIAL_BALANCE);
        } else if (request.getInitialBalance() <= 0) {
            throw new IllegalArgumentException("initialBalance must be positive");
        }
        FeeTemplate template = fees.resolve(listed, request.getFeeTemplateId());
        request.setFeeTemplateId(template.getId());
        request.setFeeTemplateName(template.getName());
        if (request.getFeeMode() == null || request.getFeeMode().trim().isEmpty()) {
            request.setFeeMode(FeeMode.from(template.getFeeMode()).name());
        } else {
            request.setFeeMode(FeeMode.from(request.getFeeMode()).name());
        }
        if (request.getFeeValue() == null) {
            request.setFeeValue(template.getFeeValue());
        }
        fees.tradingConfig(request.getInitialBalance(), request.getFeeMode(), request.getFeeValue());
        return request;
    }

    private TradingConfig tradingConfig(BacktestRequest request) {
        double balance = request.getInitialBalance() == null ? FeeTemplateService.DEFAULT_INITIAL_BALANCE
                : request.getInitialBalance();
        return new TradingConfig(balance, FeeMode.from(request.getFeeMode()),
                request.getFeeValue() == null ? 0.001 : request.getFeeValue(), 1e-6);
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
        if (request.getInitialBalance() != null) {
            params.put("initialBalance", request.getInitialBalance());
        }
        if (request.getFeeTemplateId() != null) {
            params.put("feeTemplateId", request.getFeeTemplateId());
        }
        if (request.getFeeTemplateName() != null) {
            params.put("feeTemplateName", request.getFeeTemplateName());
        }
        if (request.getFeeMode() != null) {
            params.put("feeMode", request.getFeeMode());
        }
        if (request.getFeeValue() != null) {
            params.put("feeValue", request.getFeeValue());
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
