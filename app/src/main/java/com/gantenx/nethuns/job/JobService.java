package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.strategy.CompiledStrategy;
import com.gantenx.nethuns.strategy.StrategyCompiler;
import com.gantenx.nethuns.strategy.StrategyRun;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorPoint;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.controller.IdResponse;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.report.ReportCatalog;
import com.gantenx.nethuns.strategy.SavedStrategy;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

/**
 * 回测、仿真、实盘共用的任务运行。
 */
@Slf4j
@Service
public class JobService {

    private static final int LIVE_LOOKBACK_DAYS = 180;
    private final MarketData marketData;
    private final JobRepository jobs;
    private final ReportCatalog reports;
    private final SymbolCatalog symbols;
    private final StrategyService strategies;
    private final TradeEventProxy proxy;
    private final JobStarter starter;
    private final ConcurrentHashMap<String, LivePaper> live = new ConcurrentHashMap<String, LivePaper>();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final boolean restoreOnStart;

    public JobService(MarketData marketData, JobRepository jobs, ReportCatalog reports, SymbolCatalog symbols,
            StrategyService strategies, TradeEventProxy proxy, JobStarter starter,
            @Value("${nethuns.paper.restore:true}") boolean restoreOnStart) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.reports = reports;
        this.symbols = symbols;
        this.strategies = strategies;
        this.proxy = proxy;
        this.starter = starter;
        this.restoreOnStart = restoreOnStart;
    }

    @PostConstruct
    public void restore() {
        if (restoreOnStart) {
            jobs.markPaperStopped();
        }
    }

    public Job submitBacktest(JobStart request) {
        PreparedJob prepared = starter.prepare(JobStart.backtest(request));
        Job job = prepared.getJob();
        job.setType(TradeMode.BACKTEST);
        jobs.insert(job);
        startBacktestWorker(job.getId(), prepared.getStrategyRequest());
        return job;
    }

    public Job getBacktest(String id) {
        Job job = jobs.find(id, TradeMode.BACKTEST);
        if (job == null) {
            throw new com.gantenx.nethuns.report.ReportNotFoundException("backtest job not found");
        }
        return job;
    }

    void executeBacktest(String jobId, StrategyRun request) {
        Job job = jobs.find(jobId, TradeMode.BACKTEST);
        if (job == null) {
            return;
        }
        try {
            runBacktest(jobId, request);
            job.setStatus(JobStatus.SUCCEEDED);
            job.setError(null);
        } catch (Exception e) {
            log.error("Backtest job {} failed", jobId, e);
            releaseIfCreated(jobId);
            job.setStatus(JobStatus.FAILED);
            job.setError(e.getMessage());
        }
        job.setUpdatedAt(System.currentTimeMillis());
        jobs.updateStatus(job);
    }

    public synchronized Job startPaper(JobStart request) {
        PreparedJob prepared = starter.prepare(JobStart.paper(request));
        Job job = prepared.getJob();
        Map<Long, Candle> liveBars = completedLiveBars(prepared.getSymbol(), prepared.getPeriod());

        StrategyRun strategyRequest = prepared.getStrategyRequest();
        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(strategyRequest, config);
        CompiledStrategy compiled = StrategyCompiler.compile(strategyRequest, liveBars, config);

        starter.create(prepared, compiled, config);
        PaperLiveSession session = warmSession(job.getId(), liveBars, compiled);
        LivePaper paper = runningPaper(prepared, config, session);
        persist(paper, JobStatus.RUNNING);
        live.put(paper.id, paper);
        attachMarket(paper);
        startPaperWorker(paper);
        return valuedSnapshot(paper, JobStatus.RUNNING);
    }

    public synchronized Job stopPaper(String id) {
        LivePaper paper = live.get(id);
        if (paper != null) {
            paper.running = false;
            if (paper.worker != null) {
                paper.worker.interrupt();
                paper.worker = null;
            }
            proxy.onEvent(TradeEvent.stop(id));
            detachMarket(paper);
            persist(paper, JobStatus.STOPPED);
            live.remove(id);
            jobs.markPaperStopped(id);
            Job stopped = valuedSnapshot(paper, JobStatus.STOPPED);
            proxy.release(id);
            return stopped;
        }
        Job stored = requirePaper(id);
        if (stored.getStatus() == JobStatus.RUNNING) {
            jobs.markPaperStopped(id);
            stored.setStatus(JobStatus.STOPPED);
        }
        return stored;
    }

    public List<Job> listPaper() {
        List<Job> sessions = jobs.list(TradeMode.PAPER);
        List<Job> rows = new ArrayList<Job>();
        for (Job stored : sessions) {
            LivePaper paper = live.get(stored.getId());
            if (paper != null && paper.running) {
                rows.add(summary(liveSnapshot(paper, JobStatus.RUNNING)));
            } else {
                if (stored.getStatus() == JobStatus.RUNNING) {
                    stored.setStatus(JobStatus.STOPPED);
                }
                rows.add(summary(fillStrategy(stored)));
            }
        }
        return rows;
    }

    public JobChart paperChart(String id) {
        Job session = getPaper(id);
        String symbolName = session.getSymbol();
        Symbol symbol = symbols.requireMarketSymbol(symbolName);
        String periodText = session.getPeriod() == null ? "1d" : session.getPeriod();
        Period period = symbols.requirePeriod(symbolName, periodText);
        long startedAt = session.getStartedAt() == null ? 0L : session.getStartedAt();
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
        JobChart body = new JobChart();
        body.setSymbol(symbol.name());
        body.setPeriod(period.getDesc());
        body.setStartedAt(startedAt);
        body.setCandles(candles);
        body.setIndicators(indicatorRows(session, bars, candles));
        body.setOrders(chartOrders(session.getOrders()));
        return body;
    }

    public Job getPaper(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            return valuedSnapshot(paper, JobStatus.RUNNING);
        }
        return withEquity(fillStrategy(requirePaper(id)));
    }

    public synchronized IdResponse deletePaper(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            throw new IllegalStateException("paper session is still running");
        }
        requirePaper(id);
        jobs.delete(id, TradeMode.PAPER);
        live.remove(id);
        return IdResponse.of(id);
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

    private void runBacktest(String jobId, StrategyRun request) {
        Symbol symbol = symbols.requireMarketSymbol(request.getSymbol());
        Period period = symbols.requirePeriod(request.getSymbol(), request.getPeriod());
        Map<Long, Candle> klineMap = loadKlines(symbol, period, request);
        ExecutorConfig config = ExecutorConfig.defaultConfig();
        StrategyCompiler.applyRiskAndSize(request, config);
        CompiledStrategy compiled = StrategyCompiler.compile(request, klineMap, config);
        starter.create(prepared(jobId, request), compiled, config);
        TradeRuntime runtime = proxy.runtime(jobId);
        feedBars(jobId, runtime, klineMap);
        proxy.onEvent(TradeEvent.stop(jobId));
        TradeRecord tradeRecord = runtime.getTradeRecord();
        proxy.release(jobId);
        reports.save(jobId, request, period, compiled, tradeRecord, klineMap);
    }

    private PreparedJob prepared(String jobId, StrategyRun request) {
        JobStart start = new JobStart();
        start.setSymbol(request.getSymbol());
        start.setPeriod(request.getPeriod());
        start.setStrategyId(request.getStrategyId());
        start.setInitialBalance(request.getInitialBalance());
        start.setFeeTemplateId(request.getFeeTemplateId());
        start.setStartDate(request.getStartDate());
        start.setEndDate(request.getEndDate());
        PreparedJob prepared = starter.prepare(JobStart.backtest(start));
        prepared.getJob().setId(jobId);
        return prepared;
    }

    private Map<Long, Candle> loadKlines(Symbol symbol, Period period, StrategyRun request) {
        Map<Long, Candle> klineMap = marketData.getKLineMap(symbol, period, JobDates.parseDate(request.getStartDate()),
                JobDates.parseDate(request.getEndDate()));
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("no kline data for " + symbol);
        }
        return klineMap;
    }

    private void feedBars(String jobId, TradeRuntime runtime, Map<Long, Candle> klineMap) {
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            if (runtime.isStopped()) {
                break;
            }
            proxy.onEvent(TradeEvent.bar(jobId, klineMap.get(timestamp)));
        }
    }

    private void releaseIfCreated(String jobId) {
        if (proxy.created(jobId)) {
            proxy.release(jobId);
        }
    }

    private void startBacktestWorker(final String jobId, final StrategyRun request) {
        executor.submit(new Runnable() {
            @Override
            public void run() {
                executeBacktest(jobId, request);
            }
        });
    }

    private Job requirePaper(String id) {
        Job stored = jobs.loadPaper(id);
        if (stored == null) {
            throw new JobNotFoundException("paper session not found");
        }
        if (stored.getStatus() == JobStatus.RUNNING) {
            stored.setStatus(JobStatus.STOPPED);
        }
        return fillStrategy(stored);
    }

    private Job fillStrategy(Job session) {
        if (session == null || session.getStrategyId() == null || session.getStrategyId().trim().isEmpty()) {
            return session;
        }
        try {
            SavedStrategy saved = strategies.get(session.getStrategyId());
            session.setStrategy(saved.getName());
            session.setBuyPct(saved.getBuyPct());
            session.setAddPct(saved.getAddPct() == null ? saved.getBuyPct() : saved.getAddPct());
            session.setSellPct(saved.getSellPct());
            session.setMaxPositionPct(saved.getMaxPositionPct());
            session.setStopLossPct(saved.getStopLossPct());
            session.setTakeProfitPct(saved.getTakeProfitPct());
            session.setTrailStopPct(saved.getTrailStopPct());
        } catch (RuntimeException ignored) {
            // Strategy may have been deleted after the run.
        }
        return session;
    }

    private void loop(LivePaper paper) {
        try {
            while (paper.running) {
                Candle closed;
                try {
                    closed = paper.closedBars.poll(paper.pollSeconds, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (!paper.running) {
                    break;
                }
                try {
                    if (closed != null) {
                        ingestClosed(paper, closed);
                        Candle extra;
                        while ((extra = paper.closedBars.poll()) != null) {
                            ingestClosed(paper, extra);
                        }
                    } else {
                        paper.session.ingest(fetchCompletedBars(paper.symbol, paper.period));
                    }
                    if (paper.session.getRuntime().isStopped()) {
                        stopPaper(paper.id);
                        break;
                    }
                    persist(paper, JobStatus.RUNNING);
                } catch (RuntimeException e) {
                    log.warn("PAPER live advance failed, will retry: {}", e.getMessage());
                }
            }
        } finally {
            detachMarket(paper);
        }
    }

    private void ingestClosed(LivePaper paper, Candle candle) {
        if (candle == null || candle.getTimestamp() <= paper.session.getLastTimestamp()) {
            return;
        }
        if (!completed(candle, paper.period, System.currentTimeMillis())) {
            return;
        }
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        bars.put(candle.getTimestamp(), candle);
        paper.session.ingest(bars);
    }

    private void attachMarket(final LivePaper paper) {
        if (paper.marketAttached) {
            return;
        }
        MarketStreamSupervisor.get().watchKline(paper.symbol, paper.period);
        paper.marketListener = new LiveMarketHub.Listener() {
            @Override
            public void onQuote(QuoteSnapshot quote) {}

            @Override
            public void onCandle(String symbol, String period, Candle candle, boolean closed) {
                acceptCandle(paper, symbol, period, candle);
            }
        };
        LiveMarketHub.get().addListener(paper.marketListener);
        paper.marketAttached = true;
    }

    private void detachMarket(LivePaper paper) {
        if (!paper.marketAttached) {
            return;
        }
        paper.marketAttached = false;
        if (paper.marketListener != null) {
            LiveMarketHub.get().removeListener(paper.marketListener);
            paper.marketListener = null;
        }
        if (paper.symbol != null && paper.period != null) {
            MarketStreamSupervisor.get().unwatchKline(paper.symbol, paper.period);
        }
    }

    private void acceptCandle(LivePaper paper, String symbol, String period, Candle candle) {
        if (!paper.running || candle == null || paper.symbol == null || paper.period == null) {
            return;
        }
        if (!paper.symbol.name().equals(symbol) || !paper.period.getDesc().equals(period)) {
            return;
        }
        long now = System.currentTimeMillis();
        synchronized (paper) {
            if (paper.forming != null && paper.forming.getTimestamp() < candle.getTimestamp()
                    && completed(paper.forming, paper.period, now)) {
                paper.closedBars.offer(paper.forming);
            }
            if (completed(candle, paper.period, now)) {
                paper.closedBars.offer(candle);
                paper.forming = null;
            } else if (paper.forming == null || candle.getTimestamp() >= paper.forming.getTimestamp()) {
                paper.forming = candle;
            }
        }
    }

    private void persist(LivePaper paper, JobStatus status) {
        if (paper.broker == null || paper.session == null) {
            return;
        }
        Job snapshot = valuedSnapshot(paper, status);
        jobs.savePaperSnapshot(snapshot, paper.broker.currentOrders(), paper.broker.currentTrades());
    }

    private Job liveSnapshot(LivePaper paper, JobStatus status) {
        AccountSnapshot snapshot = paper.broker.snapshot(paper.symbol);
        Job body = new Job();
        body.setId(paper.id);
        body.setType(TradeMode.PAPER);
        body.setStatus(status);
        body.setSymbol(paper.symbol.name());
        body.setStrategyId(paper.strategyId);
        body.setStrategy(paper.strategyName);
        body.setPeriod(paper.period == null ? "1d" : paper.period.getDesc());
        body.setPollSeconds(paper.pollSeconds);
        body.setBalance(paper.broker.getBalance());
        body.setQuantity(paper.broker.currentQuantity(paper.symbol));
        BigDecimal lastPrice = snapshot.getCurrentPrice(paper.symbol);
        if (status == JobStatus.STOPPED) {
            proxy.onEvent(TradeEvent.stop(paper.id));
            TradeRecord stopped = paper.session.getRuntime().getTradeRecord();
            if (stopped.getStopPrice() != null && DecimalUtils.isPositive(stopped.getStopPrice())) {
                lastPrice = stopped.getStopPrice();
            }
        }
        body.setLastPrice(lastPrice);
        body.setLastTimestamp(paper.session.getLastTimestamp());
        body.setStartedAt(paper.startedAt);
        body.setUpdatedAt(System.currentTimeMillis());
        if (status == JobStatus.STOPPED) {
            body.setEndedAt(body.getUpdatedAt());
        }
        body.setInitialBalance(paper.initialBalance);
        body.setFeeTemplateId(paper.feeTemplateId);
        body.setFeeTemplateName(paper.feeTemplateName);
        body.setFeeMode(paper.feeMode);
        body.setFeeValue(paper.feeValue);
        body.setBuyPct(paper.buyPct);
        body.setAddPct(paper.addPct);
        body.setSellPct(paper.sellPct);
        body.setMaxPositionPct(paper.maxPositionPct);
        body.setStopLossPct(paper.stopLossPct);
        body.setTakeProfitPct(paper.takeProfitPct);
        body.setTrailStopPct(paper.trailStopPct);
        body.setFees(paper.broker.getTotalFees());
        List<Order> orders = paper.broker.currentOrders();
        List<Trade> trades = paper.broker.currentTrades();
        body.setOrders(orderRows(orders));
        body.setTrades(tradeRows(trades));
        body.setPositions(positionRows(paper.broker.currentPositions(paper.symbol)));
        body.setOrderCount(orders == null ? 0 : orders.size());
        body.setTradeCount(trades == null ? 0 : trades.size());
        return body;
    }

    private Job summary(Job session) {
        Job row = withEquity(session);
        row.setOrders(new ArrayList<JobOrder>());
        row.setTrades(new ArrayList<ReportTrade>());
        row.setPositions(new ArrayList<JobPosition>());
        return row;
    }

    private Job valuedSnapshot(LivePaper paper, JobStatus status) {
        Job session = withEquity(liveSnapshot(paper, status));
        if (status == JobStatus.STOPPED && paper.session != null) {
            proxy.onEvent(TradeEvent.stop(paper.id));
            TradeRecord stopped = paper.session.getRuntime().getTradeRecord();
            if (stopped.getBalance() != null) {
                session.setEquity(stopped.getBalance());
                BigDecimal initialBalance = session.getInitialBalance();
                if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
                    initialBalance = FeeTemplateService.DEFAULT_INITIAL_BALANCE;
                }
                session.setReturnPct(DecimalUtils.multiply(
                        DecimalUtils.subtract(DecimalUtils.divide(stopped.getBalance(), initialBalance), DecimalUtils.ONE),
                        DecimalUtils.HUNDRED));
            }
        }
        return session;
    }

    private Job withEquity(Job session) {
        BigDecimal balance = DecimalUtils.nz(session.getBalance());
        BigDecimal quantity = DecimalUtils.nz(session.getQuantity());
        BigDecimal lastPrice = DecimalUtils.nz(session.getLastPrice());
        BigDecimal equity = DecimalUtils.add(balance, DecimalUtils.multiply(quantity, lastPrice));
        BigDecimal initialBalance = session.getInitialBalance();
        if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
            initialBalance = FeeTemplateService.DEFAULT_INITIAL_BALANCE;
        }
        session.setInitialBalance(initialBalance);
        session.setEquity(equity);
        session.setReturnPct(DecimalUtils.multiply(DecimalUtils.subtract(DecimalUtils.divide(equity, initialBalance), DecimalUtils.ONE),
                DecimalUtils.HUNDRED));
        return session;
    }

    private Map<Long, Candle> fetchCompletedBars(Symbol symbol, Period period) {
        long end = System.currentTimeMillis();
        long start = end - lookbackDays(period) * 24L * 3600 * 1000;
        return completedBars(marketData.getKLineMap(symbol, period, start, end), period, end);
    }

    private List<IndicatorSeries> indicatorRows(Job session, Map<Long, Candle> bars, List<ChartCandle> candles) {
        List<IndicatorSeries> rows = new ArrayList<IndicatorSeries>();
        String strategyId = session.getStrategyId();
        if (strategyId == null || strategyId.trim().isEmpty() || bars.isEmpty()) {
            return rows;
        }
        try {
            StrategyRun request = new StrategyRun();
            request.setStrategyId(strategyId);
            strategies.applyTo(request);
            ExecutorConfig config = ExecutorConfig.defaultConfig();
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, bars, config);
            compiled.refresh();
            Set<Long> visible = new LinkedHashSet<Long>();
            for (ChartCandle candle : candles) {
                visible.add(candle.getT());
            }
            for (Map.Entry<String, Map<Long, BigDecimal>> entry : compiled.getChartIndicators().entrySet()) {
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

    private static List<JobOrder> orderRows(List<Order> orders) {
        List<JobOrder> rows = new ArrayList<JobOrder>();
        if (orders == null) {
            return rows;
        }
        for (Order order : orders) {
            JobOrder row = new JobOrder();
            row.setOrderId(order.getOrderId());
            row.setTimestamp(order.getTimestamp());
            row.setSide(order.getType().name());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            row.setBroker(order.getBroker());
            row.setRefOrderId(order.getRefOrderId());
            rows.add(row);
        }
        return rows;
    }

    private static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    private static List<JobPosition> positionRows(List<Position> positions) {
        List<JobPosition> rows = new ArrayList<JobPosition>();
        if (positions == null) {
            return rows;
        }
        for (Position position : positions) {
            JobPosition row = new JobPosition();
            row.setOrderId(position.getOrderId());
            row.setPrice(position.getPrice());
            row.setQuantity(position.getQuantity());
            row.setBuyFee(position.getBuyFee());
            row.setT(position.getTimestamp());
            rows.add(row);
        }
        return rows;
    }

    private Map<Long, Candle> completedLiveBars(Symbol symbol, Period period) {
        Map<Long, Candle> liveBars = new TreeMap<Long, Candle>(fetchCompletedBars(symbol, period));
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed bars available for paper live session");
        }
        return liveBars;
    }

    private PaperLiveSession warmSession(String jobId, Map<Long, Candle> liveBars, final CompiledStrategy compiled) {
        PaperLiveSession session = new PaperLiveSession(proxy, jobId, liveBars, new Runnable() {
            @Override
            public void run() {
                compiled.refresh();
            }
        });
        session.warmup();
        return session;
    }

    private LivePaper runningPaper(PreparedJob prepared, ExecutorConfig config, PaperLiveSession session) {
        Job job = prepared.getJob();
        StrategyRun request = prepared.getStrategyRequest();
        LivePaper paper = new LivePaper();
        paper.id = job.getId();
        paper.strategyId = job.getStrategyId();
        paper.strategyName = job.getStrategy();
        paper.symbol = prepared.getSymbol();
        paper.period = prepared.getPeriod();
        paper.pollSeconds = prepared.getPollSeconds();
        paper.startedAt = job.getCreatedAt();
        paper.initialBalance = prepared.getTrading().getInitialBalance();
        paper.feeTemplateId = prepared.getFeeTemplate().getId();
        paper.feeTemplateName = prepared.getFeeTemplate().getName();
        paper.feeMode = prepared.getTrading().getFeeMode().name();
        paper.feeValue = prepared.getTrading().getFeeValue();
        paper.addPct = DecimalUtils.of(config.getDefaultAddProportion().getValue());
        paper.buyPct = request.getBuyPct();
        paper.sellPct = request.getSellPct();
        paper.maxPositionPct = request.getMaxPositionPct();
        paper.stopLossPct = request.getStopLossPct();
        paper.takeProfitPct = request.getTakeProfitPct();
        paper.trailStopPct = request.getTrailStopPct();
        paper.broker = (LedgerBroker) proxy.runtime(job.getId()).getBroker();
        paper.session = session;
        paper.running = true;
        return paper;
    }

    private void startPaperWorker(final LivePaper paper) {
        paper.worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop(paper);
            }
        }, "paper-live-" + paper.id);
        paper.worker.setDaemon(true);
        paper.worker.start();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        for (String id : new ArrayList<String>(live.keySet())) {
            try {
                stopPaper(id);
            } catch (RuntimeException e) {
                log.warn("PAPER live shutdown failed: {}", e.getMessage());
            }
        }
    }

    private static final class LivePaper {
        private String id;
        private String strategyId;
        private String strategyName;
        private Symbol symbol;
        private Period period;
        private long pollSeconds;
        private long startedAt;
        private BigDecimal initialBalance;
        private String feeTemplateId;
        private String feeTemplateName;
        private String feeMode;
        private BigDecimal feeValue;
        private BigDecimal addPct;
        private BigDecimal buyPct;
        private BigDecimal sellPct;
        private BigDecimal maxPositionPct;
        private BigDecimal stopLossPct;
        private BigDecimal takeProfitPct;
        private BigDecimal trailStopPct;
        private volatile boolean running;
        private Thread worker;
        private PaperLiveSession session;
        private LedgerBroker broker;
        private LiveMarketHub.Listener marketListener;
        private final LinkedBlockingQueue<Candle> closedBars = new LinkedBlockingQueue<Candle>();
        private Candle forming;
        private boolean marketAttached;
    }
}
