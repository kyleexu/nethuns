package com.gantenx.nethuns.paper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.CompiledStrategy;
import com.gantenx.nethuns.backtest.StrategyCompiler;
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
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeNew;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.SavedStrategy;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.ListedSymbol;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class PaperSessionService {

    private static final int LIVE_LOOKBACK_DAYS = 180;
    private static final long DEFAULT_POLL_SECONDS = 60L;
    private final MarketData marketData;
    private final PaperSessionRepository repository;
    private final SymbolCatalog symbols;
    private final StrategyService strategies;
    private final FeeTemplateService fees;
    private final TradeEventProxy proxy;
    private final ConcurrentHashMap<String, LivePaper> live = new ConcurrentHashMap<String, LivePaper>();
    private final boolean restoreOnStart;

    public PaperSessionService(MarketData marketData, PaperSessionRepository repository, SymbolCatalog symbols,
            StrategyService strategies, FeeTemplateService fees, TradeEventProxy proxy,
            @Value("${nethuns.paper.restore:true}") boolean restoreOnStart) {
        this.marketData = marketData;
        this.repository = repository;
        this.symbols = symbols;
        this.strategies = strategies;
        this.fees = fees;
        this.proxy = proxy;
        this.restoreOnStart = restoreOnStart;
    }

    @PostConstruct
    public void restore() {
        if (restoreOnStart) {
            repository.markStopped();
        }
    }

    public synchronized PaperSession start(PaperStartRequest request) {
        PaperStartRequest body = request == null ? new PaperStartRequest() : request;
        SavedStrategy strategy = requireStrategy(body.getStrategyId());
        ListedSymbol listed = resolveListed(body.getSymbol());
        Symbol symbol = symbols.requireMarketSymbol(listed.getSymbol());
        Period period = symbols.requirePeriod(symbol.name(), body.getPeriod());
        FeeTemplate template = fees.resolve(listed, body.getFeeTemplateId());
        TradingConfig trading = fees.tradingConfig(body.getInitialBalance(), template);
        Map<Long, Candle> liveBars = completedLiveBars(symbol, period);

        BacktestRequest strategyRequest = strategyRequest(strategy);
        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(strategyRequest, config);
        CompiledStrategy compiled = StrategyCompiler.compile(strategyRequest, liveBars, config);

        String jobId = newJobId();
        createTask(jobId, symbol, period, trading, compiled, config);
        PaperLiveSession session = warmSession(jobId, liveBars, compiled);
        LivePaper paper = runningPaper(jobId, strategy, symbol, period, pollSeconds(body.getPollSeconds()), trading,
                template, strategyRequest, config, session);
        persist(paper, "RUNNING");
        live.put(paper.id, paper);
        attachMarket(paper);
        startWorker(paper);
        return valuedSnapshot(paper, "RUNNING");
    }

    public synchronized PaperSession stop(String id) {
        LivePaper paper = live.get(id);
        if (paper != null) {
            paper.running = false;
            if (paper.worker != null) {
                paper.worker.interrupt();
                paper.worker = null;
            }
            proxy.onEvent(TradeEvent.stop(id));
            detachMarket(paper);
            persist(paper, "STOPPED");
            live.remove(id);
            repository.markStopped(id);
            PaperSession stopped = valuedSnapshot(paper, "STOPPED");
            proxy.release(id);
            return stopped;
        }
        PaperSession stored = require(id);
        if ("RUNNING".equals(stored.getStatus())) {
            repository.markStopped(id);
            stored.setStatus("STOPPED");
        }
        return stored;
    }

    public List<PaperSession> list() {
        List<PaperSession> sessions = repository.list();
        List<PaperSession> rows = new ArrayList<PaperSession>();
        for (PaperSession stored : sessions) {
            LivePaper paper = live.get(stored.getId());
            if (paper != null && paper.running) {
                rows.add(summary(liveSnapshot(paper, "RUNNING")));
            } else {
                if ("RUNNING".equals(stored.getStatus())) {
                    stored.setStatus("STOPPED");
                }
                rows.add(summary(fillStrategy(stored)));
            }
        }
        return rows;
    }

    public PaperChart chart(String id) {
        PaperSession session = get(id);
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
        PaperChart body = new PaperChart();
        body.setSymbol(symbol.name());
        body.setPeriod(period.getDesc());
        body.setStartedAt(startedAt);
        body.setCandles(candles);
        body.setIndicators(indicatorRows(session, bars, candles));
        body.setOrders(chartOrders(session.getOrders()));
        return body;
    }

    public PaperSession get(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            return valuedSnapshot(paper, "RUNNING");
        }
        return withEquity(fillStrategy(require(id)));
    }

    public synchronized IdResponse delete(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            throw new IllegalStateException("paper session is still running");
        }
        require(id);
        repository.delete(id);
        live.remove(id);
        return IdResponse.of(id);
    }

    private PaperSession require(String id) {
        PaperSession stored = repository.load(id);
        if (stored == null) {
            throw new PaperSessionNotFoundException("paper session not found");
        }
        if ("RUNNING".equals(stored.getStatus())) {
            stored.setStatus("STOPPED");
        }
        return fillStrategy(stored);
    }

    private PaperSession fillStrategy(PaperSession session) {
        if (session == null || session.getStrategyId() == null || session.getStrategyId().trim().isEmpty()) {
            return session;
        }
        try {
            SavedStrategy saved = strategies.get(session.getStrategyId());
            session.setStrategy(saved.getName());
            session.setStrategyName(saved.getName());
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
                        stop(paper.id);
                        break;
                    }
                    persist(paper, "RUNNING");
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

    private void persist(LivePaper paper, String status) {
        if (paper.broker == null || paper.session == null) {
            return;
        }
        PaperSession snapshot = valuedSnapshot(paper, status);
        repository.saveSnapshot(snapshot, paper.broker.currentOrders(), paper.broker.currentTrades());
    }

    private PaperSession liveSnapshot(LivePaper paper, String status) {
        AccountSnapshot snapshot = paper.broker.snapshot(paper.symbol);
        PaperSession body = new PaperSession();
        body.setId(paper.id);
        body.setStatus(status);
        body.setSymbol(paper.symbol.name());
        body.setStrategyId(paper.strategyId);
        body.setStrategy(paper.strategyName);
        body.setStrategyName(paper.strategyName);
        body.setPeriod(paper.period == null ? "1d" : paper.period.getDesc());
        body.setPollSeconds(paper.pollSeconds);
        body.setBalance(paper.broker.getBalance());
        body.setQuantity(paper.broker.currentQuantity(paper.symbol));
        BigDecimal lastPrice = snapshot.getCurrentPrice(paper.symbol);
        if ("STOPPED".equals(status)) {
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
        if ("STOPPED".equals(status)) {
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

    private PaperSession summary(PaperSession session) {
        PaperSession row = withEquity(session);
        row.setOrders(new ArrayList<PaperOrder>());
        row.setTrades(new ArrayList<ReportTrade>());
        row.setPositions(new ArrayList<PaperPosition>());
        return row;
    }

    private PaperSession valuedSnapshot(LivePaper paper, String status) {
        PaperSession session = withEquity(liveSnapshot(paper, status));
        if ("STOPPED".equals(status) && paper.session != null) {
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

    private PaperSession withEquity(PaperSession session) {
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

    static Map<Long, Candle> completedBars(Map<Long, Candle> klineMap, Period period, long now) {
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

    static Map<Long, Candle> completedDailyBars(Map<Long, Candle> klineMap) {
        return completedBars(klineMap, Period.D_1, System.currentTimeMillis());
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

    private List<IndicatorSeries> indicatorRows(PaperSession session, Map<Long, Candle> bars, List<ChartCandle> candles) {
        List<IndicatorSeries> rows = new ArrayList<IndicatorSeries>();
        String strategyId = session.getStrategyId();
        if (strategyId == null || strategyId.trim().isEmpty() || bars.isEmpty()) {
            return rows;
        }
        try {
            BacktestRequest request = new BacktestRequest();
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

    private static List<ReportOrder> chartOrders(List<PaperOrder> orders) {
        List<ReportOrder> rows = new ArrayList<ReportOrder>();
        if (orders == null) {
            return rows;
        }
        for (PaperOrder order : orders) {
            ReportOrder row = new ReportOrder();
            row.setT(order.getT());
            row.setDate(DateUtils.getDate(order.getT()));
            row.setSide(order.getSide());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            rows.add(row);
        }
        return rows;
    }

    private static List<PaperOrder> orderRows(List<Order> orders) {
        List<PaperOrder> rows = new ArrayList<PaperOrder>();
        if (orders == null) {
            return rows;
        }
        for (Order order : orders) {
            PaperOrder row = new PaperOrder();
            row.setOrderId(order.getOrderId());
            row.setT(order.getTimestamp());
            row.setSide(order.getType().name());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            rows.add(row);
        }
        return rows;
    }

    private static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    private static List<PaperPosition> positionRows(List<Position> positions) {
        List<PaperPosition> rows = new ArrayList<PaperPosition>();
        if (positions == null) {
            return rows;
        }
        for (Position position : positions) {
            PaperPosition row = new PaperPosition();
            row.setOrderId(position.getOrderId());
            row.setPrice(position.getPrice());
            row.setQuantity(position.getQuantity());
            row.setBuyFee(position.getBuyFee());
            row.setT(position.getTimestamp());
            rows.add(row);
        }
        return rows;
    }

    private SavedStrategy requireStrategy(String strategyId) {
        if (strategyId == null || strategyId.trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        return strategies.get(strategyId.trim());
    }

    private ListedSymbol resolveListed(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.trim().isEmpty()) {
            return firstListedSymbol();
        }
        return symbols.require(rawSymbol);
    }

    private ListedSymbol firstListedSymbol() {
        List<ListedSymbol> listed = symbols.listEnabled();
        if (listed.isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        return listed.get(0);
    }

    private static long pollSeconds(Long rawPollSeconds) {
        return rawPollSeconds == null || rawPollSeconds <= 0 ? DEFAULT_POLL_SECONDS : rawPollSeconds;
    }

    private Map<Long, Candle> completedLiveBars(Symbol symbol, Period period) {
        Map<Long, Candle> liveBars = new TreeMap<Long, Candle>(fetchCompletedBars(symbol, period));
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed bars available for paper live session");
        }
        return liveBars;
    }

    private BacktestRequest strategyRequest(SavedStrategy strategy) {
        BacktestRequest request = new BacktestRequest();
        request.setStrategyId(strategy.getId());
        strategies.applyTo(request);
        return request;
    }

    private static String newJobId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private void createTask(String jobId, Symbol symbol, Period period, TradingConfig trading,
            CompiledStrategy compiled, ExecutorConfig config) {
        proxy.onEvent(TradeEvent.create(new TradeNew(jobId, TradeMode.PAPER, symbol, period, trading,
                compiled.getStrategy(), config, BrokerKind.MOCK)));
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

    private LivePaper runningPaper(String jobId, SavedStrategy strategy, Symbol symbol, Period period, long pollSeconds,
            TradingConfig trading, FeeTemplate template, BacktestRequest request, ExecutorConfig config,
            PaperLiveSession session) {
        LivePaper paper = new LivePaper();
        paper.id = jobId;
        paper.strategyId = strategy.getId();
        paper.strategyName = strategy.getName();
        paper.symbol = symbol;
        paper.period = period;
        paper.pollSeconds = pollSeconds;
        paper.startedAt = System.currentTimeMillis();
        paper.initialBalance = trading.getInitialBalance();
        paper.feeTemplateId = template.getId();
        paper.feeTemplateName = template.getName();
        paper.feeMode = trading.getFeeMode().name();
        paper.feeValue = trading.getFeeValue();
        paper.addPct = DecimalUtils.of(config.getDefaultAddProportion().getValue());
        paper.buyPct = request.getBuyPct();
        paper.sellPct = request.getSellPct();
        paper.maxPositionPct = request.getMaxPositionPct();
        paper.stopLossPct = request.getStopLossPct();
        paper.takeProfitPct = request.getTakeProfitPct();
        paper.trailStopPct = request.getTrailStopPct();
        paper.broker = (LedgerBroker) proxy.runtime(jobId).getBroker();
        paper.session = session;
        paper.running = true;
        return paper;
    }

    private void startWorker(final LivePaper paper) {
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
        for (String id : new ArrayList<String>(live.keySet())) {
            try {
                stop(id);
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
