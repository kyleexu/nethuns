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
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.report.ReportIds;
import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class BacktestService {

    private static final Gson GSON = new Gson();

    private final MarketData marketData;
    private final BacktestJobRepository jobs;
    private final ReportCatalog reports;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BacktestService(MarketData marketData, BacktestJobRepository jobs, ReportCatalog reports) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
    }

    public BacktestJob submit(BacktestRequest request) {
        BacktestRequest normalized = normalize(request);
        BacktestJob job = new BacktestJob();
        job.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        job.setStatus("QUEUED");
        job.setSymbol(normalized.getSymbol());
        job.setPeriod(normalized.getPeriod());
        job.setStartDate(normalized.getStartDate());
        job.setEndDate(normalized.getEndDate());
        job.setStrategy(normalized.getStrategy());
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
            Symbol symbol = Symbol.valueOf(request.getSymbol());
            Period period = Period.fromDesc(request.getPeriod());
            long start = parseDate(request.getStartDate());
            long end = parseDate(request.getEndDate());
            Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, period, start, end);
            if (klineMap == null || klineMap.isEmpty()) {
                throw new IllegalStateException("no kline data for " + symbol);
            }
            RsiIndicator rsiIndicator = new RsiIndicator(klineMap);
            CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, request.getRsiBuy());
            CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, request.getRsiSell());
            ExecutorConfig config = ExecutorConfig.defaultConfig().setExportFilePrefix("rsi_strategy_result");
            RuleBasedTradingStrategy strategy =
                    new RuleBasedTradingStrategy("RSI Strategy", buyRule, sellRule, config);
            TradeExecutor tradeExecutor = new TradeExecutor(klineMap, symbol, strategy, config,
                    BrokerFactory.createBacktest(symbol, klineMap));
            tradeExecutor.addIndicator("RSI", rsiIndicator.getResultMap());
            tradeExecutor.setReportMeta(reportMeta(request, period));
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

    private static BacktestRequest normalize(BacktestRequest request) {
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
            request.setStrategy("RSI");
        }
        if (!"RSI".equalsIgnoreCase(request.getStrategy())) {
            throw new IllegalArgumentException("only RSI strategy is supported");
        }
        if (request.getRsiBuy() == null) {
            request.setRsiBuy(30.0);
        }
        if (request.getRsiSell() == null) {
            request.setRsiSell(70.0);
        }
        Symbol.valueOf(request.getSymbol().trim().toUpperCase());
        request.setSymbol(request.getSymbol().trim().toUpperCase());
        Period.fromDesc(request.getPeriod());
        parseDate(request.getStartDate());
        parseDate(request.getEndDate());
        return request;
    }

    static Map<String, Object> reportMeta(BacktestRequest request, Period period) {
        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("rsiPeriod", Constants.RSI_PERIOD);
        params.put("rsiBuy", request.getRsiBuy());
        params.put("rsiSell", request.getRsiSell());
        Map<String, Object> meta = new LinkedHashMap<String, Object>();
        meta.put("strategy", request.getStrategy() == null ? "RSI" : request.getStrategy().toUpperCase());
        meta.put("period", period.getDesc());
        meta.put("params", params);
        return meta;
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
