package com.gantenx.nethuns.job;

import com.gantenx.nethuns.commons.ReportNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.model.job.JobChart;
import com.gantenx.nethuns.model.job.JobOrder;
import com.gantenx.nethuns.model.job.JobStart;
import com.gantenx.nethuns.persistence.JobRepository;
import static com.gantenx.nethuns.model.converter.JobConverter.toJob;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.service.StrategyCompiler;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorPoint;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.controller.model.IdResponse;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

/**
 * 回测、仿真、实盘共用的任务入口。启动走 {@link JobLauncher}。
 */
@Slf4j
@Service
public class JobService {

    private static final int LIVE_LOOKBACK_DAYS = 180;
    private final MarketData marketData;
    private final JobRepository jobs;
    private final SymbolCatalog symbols;
    private final StrategyService strategies;
    private final PaperLauncher papers;
    private final JobLauncher launcher;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final boolean restoreOnStart;

    public JobService(MarketData marketData, JobRepository jobs, JobOrderStore orders, ReportCatalog reports,
            SymbolCatalog symbols, StrategyService strategies, FeeTemplateService fees, TradeEventProxy proxy,
            JobStarter starter, @Value("${nethuns.paper.restore:true}") boolean restoreOnStart) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.symbols = symbols;
        this.strategies = strategies;
        this.papers = new PaperLauncher(marketData, jobs, orders, fees, strategies, proxy, symbols);
        this.launcher = new JobLauncher(starter, marketData, jobs, reports, symbols, proxy, executor, papers);
        this.restoreOnStart = restoreOnStart;
    }

    @PostConstruct
    public void restore() {
        if (restoreOnStart) {
            jobs.markPaperStopped();
        }
    }

    public Job start(JobStart start) {
        if (start == null) {
            start = new JobStart();
        }
        if (start.getType() == TradeMode.BACKTEST) {
            return launcher.start(JobStart.backtest(start));
        }
        if (start.getType() == TradeMode.PAPER) {
            return launcher.start(JobStart.paper(start));
        }
        if (start.getType() == TradeMode.LIVE) {
            throw new IllegalArgumentException("live is not available");
        }
        throw new IllegalArgumentException("type is required");
    }

    public Job getBacktest(String id) {
        Job job = toJob(jobs.find(id, TradeMode.BACKTEST.name()));
        if (job == null) {
            throw new ReportNotFoundException("backtest job not found");
        }
        return job;
    }

    public List<Job> listPaper() {
        return papers.list();
    }

    public Job getPaper(String id) {
        return papers.get(id);
    }

    public synchronized Job stopPaper(String id) {
        return papers.stop(id);
    }

    public synchronized IdResponse deletePaper(String id) {
        return papers.delete(id);
    }

    public JobChart paperChart(String id) {
        Job job = getPaper(id);
        String symbolName = job.getSymbol();
        Symbol symbol = symbols.requireMarketSymbol(symbolName);
        String periodText = job.getPeriod() == null ? "1d" : job.getPeriod();
        Period period = symbols.requirePeriod(symbolName, periodText);
        long startedAt = job.getStartedAt() == null ? 0L : job.getStartedAt();
        long now = System.currentTimeMillis();
        long fetchStart = Math.max(0L, startedAt - lookbackDays(period) * 24L * 3600 * 1000);
        Map<Long, Candle> history = marketData.getKLineMap(symbol, period, fetchStart, now);
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        if (history != null) {
            bars.putAll(history);
        }
        long periodMs = period.getMillisecond();
        List<ChartCandle> candles = new ArrayList<ChartCandle>();
        for (Map.Entry<Long, Candle> entry : bars.entrySet()) {
            if (entry.getKey() + periodMs <= startedAt || entry.getKey() > now) {
                continue;
            }
            candles.add(candleRow(entry.getKey(), entry.getValue()));
        }
        JobChart chart = new JobChart();
        chart.setSymbol(symbol.name());
        chart.setPeriod(period.getDesc());
        chart.setStartedAt(startedAt);
        chart.setCandles(candles);
        chart.setIndicators(indicatorRows(job, bars, candles));
        chart.setOrders(chartOrders(job.getOrders()));
        return chart;
    }

    static int lookbackDays(Period period) {
        if (period == Period.H_4) {
            return 30;
        }
        if (period == Period.H_1) {
            return 14;
        }
        if (period == Period.M_30 || period == Period.M_15) {
            return 7;
        }
        if (period == Period.M_1) {
            return 1;
        }
        return LIVE_LOOKBACK_DAYS;
    }

    public static Map<Long, Candle> completedBars(Map<Long, Candle> klineMap, Period period, long now) {
        Map<Long, Candle> completed = new TreeMap<Long, Candle>();
        if (klineMap == null) {
            return completed;
        }
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            if (completed(entry.getValue(), period, now)) {
                completed.put(entry.getKey(), entry.getValue());
            }
        }
        return completed;
    }

    static boolean completed(Candle candle, Period period, long now) {
        if (candle == null) {
            return false;
        }
        if (period == null || period == Period.D_1 || period == Period.CSV) {
            long today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
            return candle.getTimestamp() < today;
        }
        return candle.getTimestamp() + period.getMillisecond() <= now;
    }

    private List<IndicatorSeries> indicatorRows(Job job, Map<Long, Candle> bars, List<ChartCandle> candles) {
        List<IndicatorSeries> rows = new ArrayList<IndicatorSeries>();
        String strategyId = job.getStrategyId();
        if (strategyId == null || strategyId.trim().isEmpty() || bars.isEmpty()) {
            return rows;
        }
        try {
            CompiledStrategy strategy = compileChart(strategyId, bars);
            strategy.refresh();
            Set<Long> visible = new LinkedHashSet<Long>();
            for (ChartCandle candle : candles) {
                visible.add(candle.getT());
            }
            for (Map.Entry<String, Map<Long, BigDecimal>> entry : strategy.getChartIndicators().entrySet()) {
                IndicatorSeries series = new IndicatorSeries();
                series.setName(entry.getKey());
                List<IndicatorPoint> values = new ArrayList<IndicatorPoint>();
                if (entry.getValue() != null) {
                    List<Long> timestamps = new ArrayList<Long>(entry.getValue().keySet());
                    java.util.Collections.sort(timestamps);
                    for (Long timestamp : timestamps) {
                        BigDecimal value = entry.getValue().get(timestamp);
                        if (value == null || !visible.contains(timestamp)) {
                            continue;
                        }
                        IndicatorPoint point = new IndicatorPoint();
                        point.setT(timestamp);
                        point.setV(value);
                        values.add(point);
                    }
                }
                series.setValues(values);
                rows.add(series);
            }
        } catch (RuntimeException e) {
            log.warn("PAPER chart indicators unavailable: {}", e.getMessage());
        }
        return rows;
    }

    private static ChartCandle candleRow(long timestamp, Candle candle) {
        ChartCandle row = new ChartCandle();
        row.setT(timestamp);
        row.setDate(DateUtils.getDate(timestamp));
        row.setOpen(candle.getOpen());
        row.setHigh(candle.getHigh());
        row.setLow(candle.getLow());
        row.setClose(candle.getClose());
        row.setVolume(candle.getVolume());
        return row;
    }

    private static List<ReportOrder> chartOrders(List<JobOrder> orders) {
        List<ReportOrder> rows = new ArrayList<ReportOrder>();
        if (orders == null) {
            return rows;
        }
        for (JobOrder order : orders) {
            ReportOrder row = new ReportOrder();
            row.setT(order.getTimestamp());
            row.setDate(DateUtils.getDate(order.getTimestamp()));
            row.setSide(order.getSide());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            row.setBroker(order.getBroker());
            row.setRefOrderId(order.getRefOrderId());
            rows.add(row);
        }
        return rows;
    }

    private CompiledStrategy compileChart(String strategyId, Map<Long, Candle> bars) {
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategyId(strategyId);
        strategies.applyTo(strategy);
        ExecutorConfig config = ExecutorConfig.defaultConfig();
        StrategyCompiler.applyRiskAndSize(strategy, config);
        return StrategyCompiler.compile(strategy, bars, config);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        papers.shutdown();
    }
}
