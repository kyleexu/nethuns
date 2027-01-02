package com.gantenx.nethuns.job;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.strategy.CompiledStrategy;
import com.gantenx.nethuns.strategy.StrategyCompiler;
import com.gantenx.nethuns.strategy.StrategyRun;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

/**
 * 回测和仿真共用的启动：准备任务、取 K 线、编译策略、创建执行器。
 * K 线来源和创建之后的运行按类型分开。
 */
@Slf4j
final class JobLauncher {

    private final JobStarter starter;
    private final MarketData marketData;
    private final JobRepository jobs;
    private final ReportCatalog reports;
    private final SymbolCatalog symbols;
    private final TradeEventProxy proxy;
    private final ExecutorService executor;
    private final PaperLauncher papers;

    JobLauncher(JobStarter starter, MarketData marketData, JobRepository jobs, ReportCatalog reports,
            SymbolCatalog symbols, TradeEventProxy proxy, ExecutorService executor, PaperLauncher papers) {
        this.starter = starter;
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
        this.symbols = symbols;
        this.proxy = proxy;
        this.executor = executor;
        this.papers = papers;
    }

    Job start(JobStart start) {
        PreparedJob job = starter.prepare(start);
        if (job.getJob().getType() == TradeMode.BACKTEST) {
            jobs.insert(job.getJob());
            executor.submit(new Runnable() {
                @Override
                public void run() {
                    executeBacktest(job);
                }
            });
            return job.getJob();
        }
        return openPaper(job);
    }

    private synchronized Job openPaper(PreparedJob job) {
        return open(job);
    }

    private Job open(PreparedJob job) {
        Map<Long, Candle> bars = bars(job);
        ExecutorConfig config = config(job);
        CompiledStrategy strategy = compile(job.getStrategy(), bars, config);
        starter.create(job, strategy, config);
        if (job.getJob().getType() == TradeMode.BACKTEST) {
            finishBacktest(job, strategy, bars);
            return job.getJob();
        }
        return papers.begin(job, strategy, bars, config);
    }

    private Map<Long, Candle> bars(PreparedJob job) {
        if (job.getJob().getType() == TradeMode.BACKTEST) {
            return backtestBars(job);
        }
        return papers.bars(job);
    }

    private Map<Long, Candle> backtestBars(PreparedJob job) {
        StrategyRun strategy = job.getStrategy();
        Symbol symbol = symbols.requireMarketSymbol(strategy.getSymbol());
        Period period = symbols.requirePeriod(strategy.getSymbol(), strategy.getPeriod());
        Map<Long, Candle> bars = marketData.getKLineMap(symbol, period, JobDates.parseDate(strategy.getStartDate()),
                JobDates.parseDate(strategy.getEndDate()));
        if (bars == null || bars.isEmpty()) {
            throw new IllegalStateException("no kline data for " + symbol);
        }
        return bars;
    }

    private static ExecutorConfig config(PreparedJob job) {
        ExecutorConfig config = ExecutorConfig.defaultConfig();
        if (job.getJob().getType() == TradeMode.PAPER) {
            config.setVerboseLogging(true);
        }
        return config;
    }

    private void executeBacktest(PreparedJob job) {
        if (jobs.find(job.getJob().getId(), TradeMode.BACKTEST) == null) {
            return;
        }
        try {
            open(job);
            job.getJob().setStatus(JobStatus.SUCCEEDED);
            job.getJob().setError(null);
        } catch (Exception e) {
            log.error("Backtest job {} failed", job.getJob().getId(), e);
            releaseIfCreated(job.getJob().getId());
            job.getJob().setStatus(JobStatus.FAILED);
            job.getJob().setError(e.getMessage());
        }
        job.getJob().setUpdatedAt(System.currentTimeMillis());
        jobs.updateStatus(job.getJob());
    }

    private void finishBacktest(PreparedJob job, CompiledStrategy strategy, Map<Long, Candle> bars) {
        String jobId = job.getJob().getId();
        TradeRuntime runtime = proxy.runtime(jobId);
        feed(jobId, runtime, bars);
        proxy.onEvent(TradeEvent.stop(jobId));
        TradeRecord trades = runtime.getTradeRecord();
        proxy.release(jobId);
        Period period = symbols.requirePeriod(job.getStrategy().getSymbol(), job.getStrategy().getPeriod());
        reports.save(jobId, job.getStrategy(), period, strategy.getName(), trades, bars);
    }

    private void feed(String jobId, TradeRuntime runtime, Map<Long, Candle> bars) {
        List<Long> timestamps = new ArrayList<Long>(bars.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            if (runtime.isStopped()) {
                break;
            }
            proxy.onEvent(TradeEvent.bar(jobId, bars.get(timestamp)));
        }
    }

    private void releaseIfCreated(String jobId) {
        if (proxy.created(jobId)) {
            proxy.release(jobId);
        }
    }

    private static CompiledStrategy compile(StrategyRun strategy, Map<Long, Candle> bars, ExecutorConfig config) {
        StrategyCompiler.applyRiskAndSize(strategy, config);
        return StrategyCompiler.compile(strategy, bars, config);
    }
}
