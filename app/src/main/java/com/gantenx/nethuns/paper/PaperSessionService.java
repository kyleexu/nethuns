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
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.market.MarketData;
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
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.execution.ExecutionSource;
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
    private final ConcurrentHashMap<String, LivePaper> live = new ConcurrentHashMap<String, LivePaper>();
    private final boolean restoreOnStart;

    public PaperSessionService(MarketData marketData, PaperSessionRepository repository, SymbolCatalog symbols,
            StrategyService strategies, FeeTemplateService fees,
            @Value("${nethuns.paper.restore:true}") boolean restoreOnStart) {
        this.marketData = marketData;
        this.repository = repository;
        this.symbols = symbols;
        this.strategies = strategies;
        this.fees = fees;
        this.restoreOnStart = restoreOnStart;
    }

    @PostConstruct
    public void restore() {
        if (restoreOnStart) {
            repository.markStopped();
        }
    }

    public synchronized PaperSession start(String rawSymbol, String rawStrategyId, Long rawPollSeconds) {
        return start(rawSymbol, rawStrategyId, rawPollSeconds, null, null, null, null);
    }

    public synchronized PaperSession start(String rawSymbol, String rawStrategyId, Long rawPollSeconds,
            BigDecimal rawInitialBalance, String rawFeeTemplateId, String rawFeeMode, BigDecimal rawFeeValue) {
        return start(rawSymbol, rawStrategyId, rawPollSeconds, rawInitialBalance, rawFeeTemplateId, rawFeeMode, rawFeeValue,
                null);
    }

    public synchronized PaperSession start(String rawSymbol, String rawStrategyId, Long rawPollSeconds,
            BigDecimal rawInitialBalance, String rawFeeTemplateId, String rawFeeMode, BigDecimal rawFeeValue, String rawPeriod) {
        if (rawStrategyId == null || rawStrategyId.trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        SavedStrategy saved = strategies.get(rawStrategyId.trim());
        ListedSymbol listed = rawSymbol == null || rawSymbol.trim().isEmpty() ? firstListedSymbol()
                : symbols.require(rawSymbol);
        Symbol symbol = symbols.requireMarketSymbol(listed.getSymbol());
        Period period = symbols.requirePeriod(symbol.name(), rawPeriod);
        long pollSeconds = rawPollSeconds == null || rawPollSeconds <= 0 ? DEFAULT_POLL_SECONDS : rawPollSeconds;
        FeeTemplate template = fees.resolve(listed, rawFeeTemplateId);
        TradingConfig trading = fees.tradingConfig(rawInitialBalance, template);
        final Map<Long, Candle> liveBars = new TreeMap<Long, Candle>(fetchCompletedBars(symbol, period));
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed bars available for paper live session");
        }
        BacktestRequest request = new BacktestRequest();
        request.setStrategyId(saved.getId());
        strategies.applyTo(request);
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(request, config);
        BigDecimal addPct = DecimalUtils.of(config.getDefaultAddProportion().getValue());
        final CompiledStrategy compiled = StrategyCompiler.compile(request, liveBars, config);
        Broker created = BrokerFactory.createBarDriven(ExecutionSource.PAPER, trading);
        LedgerBroker broker = (LedgerBroker) created;
        TradeRuntime runtime = new TradeRuntime(symbol, compiled.getStrategy(), config, broker);
        final PaperLiveSession session = new PaperLiveSession(runtime, liveBars, new Runnable() {
            @Override
            public void run() {
                compiled.refresh();
            }
        });
        session.warmup();
        final LivePaper paper = new LivePaper();
        paper.id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        paper.strategyId = saved.getId();
        paper.strategyName = saved.getName();
        paper.symbol = symbol;
        paper.period = period;
        paper.pollSeconds = pollSeconds;
        paper.startedAt = System.currentTimeMillis();
        paper.initialBalance = trading.getInitialBalance();
        paper.feeTemplateId = template.getId();
        paper.feeTemplateName = template.getName();
        paper.feeMode = trading.getFeeMode().name();
        paper.feeValue = trading.getFeeValue();
        paper.addPct = addPct;
        paper.buyPct = request.getBuyPct();
        paper.sellPct = request.getSellPct();
        paper.maxPositionPct = request.getMaxPositionPct();
        paper.stopLossPct = request.getStopLossPct();
        paper.takeProfitPct = request.getTakeProfitPct();
        paper.trailStopPct = request.getTrailStopPct();
        paper.broker = broker;
        paper.session = session;
        paper.running = true;
        persist(paper, "RUNNING");
        live.put(paper.id, paper);
        paper.worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop(paper);
            }
        }, "paper-live-" + paper.id);
        paper.worker.setDaemon(true);
        paper.worker.start();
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
            paper.session.getRuntime().stop();
            persist(paper, "STOPPED");
            live.remove(id);
            repository.markStopped(id);
            return valuedSnapshot(paper, "STOPPED");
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
        while (paper.running) {
            try {
                Thread.sleep(paper.pollSeconds * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (!paper.running) {
                break;
            }
            try {
                paper.session.ingest(fetchCompletedBars(paper.symbol, paper.period));
                if (paper.session.getRuntime().isStopped()) {
                    stop(paper.id);
                    break;
                }
                persist(paper, "RUNNING");
            } catch (RuntimeException e) {
                log.warn("PAPER live poll failed, will retry: {}", e.getMessage());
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
            TradeRecord stopped = paper.session.getRuntime().stop();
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
            TradeRecord stopped = paper.session.getRuntime().stop();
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
        if (period == null || period == Period.D_1 || period == Period.CSV) {
            return completedDailyBars(klineMap);
        }
        Map<Long, Candle> completed = new TreeMap<Long, Candle>();
        if (klineMap == null) {
            return completed;
        }
        long duration = period.getMillisecond();
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            if (entry.getKey() + duration <= now) {
                completed.put(entry.getKey(), entry.getValue());
            }
        }
        return completed;
    }

    static Map<Long, Candle> completedDailyBars(Map<Long, Candle> klineMap) {
        Map<Long, Candle> completed = new TreeMap<Long, Candle>();
        long today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        if (klineMap == null) {
            return completed;
        }
        for (Map.Entry<Long, Candle> entry : klineMap.entrySet()) {
            if (entry.getKey() < today) {
                completed.put(entry.getKey(), entry.getValue());
            }
        }
        return completed;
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
            ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false);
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

    private ListedSymbol firstListedSymbol() {
        List<ListedSymbol> listed = symbols.listEnabled();
        if (listed.isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        return listed.get(0);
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
    }
}
