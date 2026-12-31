package com.gantenx.nethuns.paper;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.CompiledStrategy;
import com.gantenx.nethuns.backtest.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.execution.ExecutionSource;
import com.gantenx.nethuns.execution.paper.PaperBroker;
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

    public PaperSessionService(MarketData marketData, PaperSessionRepository repository, SymbolCatalog symbols,
            StrategyService strategies, FeeTemplateService fees) {
        this.marketData = marketData;
        this.repository = repository;
        this.symbols = symbols;
        this.strategies = strategies;
        this.fees = fees;
    }

    @PostConstruct
    public void restore() {
        repository.markStopped();
    }

    public synchronized Map<String, Object> start(String rawSymbol, String rawStrategyId, Long rawPollSeconds) {
        return start(rawSymbol, rawStrategyId, rawPollSeconds, null, null, null, null);
    }

    public synchronized Map<String, Object> start(String rawSymbol, String rawStrategyId, Long rawPollSeconds,
            Double rawInitialBalance, String rawFeeTemplateId, String rawFeeMode, Double rawFeeValue) {
        return start(rawSymbol, rawStrategyId, rawPollSeconds, rawInitialBalance, rawFeeTemplateId, rawFeeMode, rawFeeValue,
                null);
    }

    public synchronized Map<String, Object> start(String rawSymbol, String rawStrategyId, Long rawPollSeconds,
            Double rawInitialBalance, String rawFeeTemplateId, String rawFeeMode, Double rawFeeValue, String rawPeriod) {
        return start(rawSymbol, rawStrategyId, rawPollSeconds, rawInitialBalance, rawFeeTemplateId, rawFeeMode, rawFeeValue,
                rawPeriod, null);
    }

    public synchronized Map<String, Object> start(String rawSymbol, String rawStrategyId, Long rawPollSeconds,
            Double rawInitialBalance, String rawFeeTemplateId, String rawFeeMode, Double rawFeeValue, String rawPeriod,
            Double rawAddPct) {
        if (rawStrategyId == null || rawStrategyId.trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        SavedStrategy saved = strategies.get(rawStrategyId.trim());
        ListedSymbol listed = rawSymbol == null || rawSymbol.trim().isEmpty() ? symbols.require("QQQUSD")
                : symbols.require(rawSymbol);
        Symbol symbol = symbols.requireMarketSymbol(listed.getSymbol());
        Period period = symbols.requirePeriod(symbol.name(), rawPeriod);
        long pollSeconds = rawPollSeconds == null || rawPollSeconds <= 0 ? DEFAULT_POLL_SECONDS : rawPollSeconds;
        FeeTemplate template = fees.resolve(listed, rawFeeTemplateId);
        String feeMode = rawFeeMode == null || rawFeeMode.trim().isEmpty() ? template.getFeeMode() : rawFeeMode;
        Double feeValue = rawFeeValue == null ? template.getFeeValue() : rawFeeValue;
        TradingConfig trading = fees.tradingConfig(rawInitialBalance, feeMode, feeValue);
        final Map<Long, Candle> liveBars = new TreeMap<Long, Candle>(fetchCompletedBars(symbol, period));
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed bars available for paper live session");
        }
        BacktestRequest request = new BacktestRequest();
        request.setStrategyId(saved.getId());
        strategies.applyTo(request);
        if (rawAddPct != null) {
            request.setAddPct(rawAddPct);
        }
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(request, config);
        double addPct = config.getDefaultAddProportion().getValue();
        final CompiledStrategy compiled = StrategyCompiler.compile(request, liveBars, config);
        PaperBroker broker = (PaperBroker) BrokerFactory.createBarDriven(ExecutionSource.PAPER, trading);
        PaperRuntime runtime = new PaperRuntime(symbol, compiled.getStrategy(), config, broker);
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
        return withEquity(liveSnapshot(paper, "RUNNING"));
    }

    public synchronized Map<String, Object> stop(String id) {
        LivePaper paper = live.get(id);
        if (paper != null) {
            paper.running = false;
            if (paper.worker != null) {
                paper.worker.interrupt();
                paper.worker = null;
            }
            persist(paper, "STOPPED");
            live.remove(id);
            repository.markStopped(id);
            return withEquity(liveSnapshot(paper, "STOPPED"));
        }
        Map<String, Object> stored = require(id);
        if ("RUNNING".equals(stored.get("status"))) {
            repository.markStopped(id);
            stored.put("status", "STOPPED");
        }
        return stored;
    }

    public List<Map<String, Object>> list() {
        List<Map<String, Object>> sessions = repository.list();
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> stored : sessions) {
            String id = String.valueOf(stored.get("id"));
            LivePaper paper = live.get(id);
            if (paper != null && paper.running) {
                rows.add(summary(liveSnapshot(paper, "RUNNING")));
            } else {
                if ("RUNNING".equals(stored.get("status"))) {
                    stored.put("status", "STOPPED");
                }
                rows.add(summary(stored));
            }
        }
        return rows;
    }

    public Map<String, Object> chart(String id) {
        Map<String, Object> session = get(id);
        String symbolName = String.valueOf(session.get("symbol"));
        Symbol symbol = symbols.requireMarketSymbol(symbolName);
        String periodText = session.get("period") == null ? "1d" : String.valueOf(session.get("period"));
        Period period = symbols.requirePeriod(symbolName, periodText);
        long startedAt = asLong(session.get("startedAt"));
        long now = System.currentTimeMillis();
        long fetchStart = Math.max(0L, startedAt - lookbackDays(period) * 24L * 3600 * 1000);
        Map<Long, Candle> history = marketData.getKLineMap(symbol, period, fetchStart, now);
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        if (history != null) {
            bars.putAll(history);
        }
        long periodMs = period.getMillisecond();
        List<Map<String, Object>> candles = new ArrayList<Map<String, Object>>();
        for (Map.Entry<Long, Candle> entry : bars.entrySet()) {
            if (entry.getKey() + periodMs <= startedAt || entry.getKey() > now) {
                continue;
            }
            candles.add(candleRow(entry.getKey(), entry.getValue()));
        }
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("symbol", symbol.name());
        body.put("period", period.getDesc());
        body.put("startedAt", startedAt);
        body.put("candles", candles);
        body.put("indicators", indicatorRows(session, bars, candles));
        body.put("orders", chartOrders(session.get("orders")));
        return body;
    }

    public Map<String, Object> get(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            return withEquity(liveSnapshot(paper, "RUNNING"));
        }
        return withEquity(require(id));
    }

    public synchronized Map<String, Object> delete(String id) {
        LivePaper paper = live.get(id);
        if (paper != null && paper.running) {
            throw new IllegalStateException("paper session is still running");
        }
        require(id);
        repository.delete(id);
        live.remove(id);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("id", id);
        return body;
    }

    private Map<String, Object> require(String id) {
        Map<String, Object> stored = repository.load(id);
        if (stored == null) {
            throw new PaperSessionNotFoundException("paper session not found");
        }
        if ("RUNNING".equals(stored.get("status"))) {
            stored.put("status", "STOPPED");
        }
        return stored;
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
        AccountSnapshot snapshot = paper.broker.snapshot(paper.symbol);
        repository.saveSnapshot(paper.id, status, paper.symbol, paper.strategyId,
                paper.period == null ? "1d" : paper.period.getDesc(), paper.pollSeconds, paper.broker.getBalance(),
                paper.broker.currentQuantity(paper.symbol), snapshot.getCurrentPrice(paper.symbol),
                paper.session.getLastTimestamp(), paper.startedAt, paper.initialBalance, paper.feeTemplateId,
                paper.feeTemplateName, paper.feeMode, paper.feeValue, paper.addPct, paper.broker.currentOrders(),
                paper.broker.currentPositions(paper.symbol));
    }

    private Map<String, Object> liveSnapshot(LivePaper paper, String status) {
        AccountSnapshot snapshot = paper.broker.snapshot(paper.symbol);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("id", paper.id);
        body.put("status", status);
        body.put("symbol", paper.symbol.name());
        body.put("strategyId", paper.strategyId);
        body.put("strategyName", paper.strategyName);
        body.put("period", paper.period == null ? "1d" : paper.period.getDesc());
        body.put("pollSeconds", paper.pollSeconds);
        body.put("balance", paper.broker.getBalance());
        body.put("quantity", paper.broker.currentQuantity(paper.symbol));
        body.put("lastPrice", snapshot.getCurrentPrice(paper.symbol));
        body.put("lastTimestamp", paper.session.getLastTimestamp());
        body.put("startedAt", paper.startedAt);
        body.put("updatedAt", System.currentTimeMillis());
        body.put("initialBalance", paper.initialBalance);
        body.put("feeTemplateId", paper.feeTemplateId);
        body.put("feeTemplateName", paper.feeTemplateName);
        body.put("feeMode", paper.feeMode);
        body.put("feeValue", paper.feeValue);
        body.put("addPct", paper.addPct);
        body.put("orders", orderRows(paper.broker.currentOrders()));
        body.put("positions", positionRows(paper.broker.currentPositions(paper.symbol)));
        return body;
    }

    private Map<String, Object> summary(Map<String, Object> session) {
        Map<String, Object> row = withEquity(session);
        row.remove("orders");
        row.remove("positions");
        return row;
    }

    private Map<String, Object> withEquity(Map<String, Object> session) {
        Map<String, Object> row = new LinkedHashMap<String, Object>(session);
        double balance = asDouble(session.get("balance"));
        double quantity = asDouble(session.get("quantity"));
        double lastPrice = asDouble(session.get("lastPrice"));
        double equity = balance + quantity * lastPrice;
        double initialBalance = asDouble(session.get("initialBalance"));
        if (initialBalance <= 0) {
            initialBalance = FeeTemplateService.DEFAULT_INITIAL_BALANCE;
        }
        row.put("initialBalance", initialBalance);
        row.put("equity", equity);
        row.put("returnPct", (equity / initialBalance - 1) * 100);
        return row;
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

    private List<Map<String, Object>> indicatorRows(Map<String, Object> session, Map<Long, Candle> bars,
            List<Map<String, Object>> candles) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        Object strategyId = session.get("strategyId");
        if (strategyId == null || String.valueOf(strategyId).trim().isEmpty() || bars.isEmpty()) {
            return rows;
        }
        try {
            BacktestRequest request = new BacktestRequest();
            request.setStrategyId(String.valueOf(strategyId));
            strategies.applyTo(request);
            ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false);
            StrategyCompiler.applyRiskAndSize(request, config);
            CompiledStrategy compiled = StrategyCompiler.compile(request, bars, config);
            compiled.refresh();
            java.util.Set<Long> visible = new java.util.LinkedHashSet<Long>();
            for (Map<String, Object> candle : candles) {
                visible.add(asLong(candle.get("t")));
            }
            for (Map.Entry<String, Map<Long, Double>> entry : compiled.getChartIndicators().entrySet()) {
                Map<String, Object> series = new LinkedHashMap<String, Object>();
                series.put("name", entry.getKey());
                List<Map<String, Object>> values = new ArrayList<Map<String, Object>>();
                if (entry.getValue() != null) {
                    List<Long> timestamps = new ArrayList<Long>(entry.getValue().keySet());
                    java.util.Collections.sort(timestamps);
                    for (Long timestamp : timestamps) {
                        Double value = entry.getValue().get(timestamp);
                        if (value == null || !visible.contains(timestamp)) {
                            continue;
                        }
                        Map<String, Object> point = new LinkedHashMap<String, Object>();
                        point.put("t", timestamp);
                        point.put("v", value);
                        values.add(point);
                    }
                }
                series.put("values", values);
                rows.add(series);
            }
        } catch (RuntimeException e) {
            log.warn("PAPER chart indicators unavailable: {}", e.getMessage());
        }
        return rows;
    }

    private static Map<String, Object> candleRow(long timestamp, Candle candle) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("t", timestamp);
        row.put("date", DateUtils.getDate(timestamp));
        row.put("open", candle.getOpen());
        row.put("high", candle.getHigh());
        row.put("low", candle.getLow());
        row.put("close", candle.getClose());
        row.put("volume", candle.getVolume());
        return row;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> chartOrders(Object raw) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (!(raw instanceof List)) {
            return rows;
        }
        for (Object item : (List<Object>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> order = (Map<String, Object>) item;
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            long timestamp = asLong(order.get("t"));
            row.put("t", timestamp);
            row.put("date", DateUtils.getDate(timestamp));
            row.put("side", order.get("side"));
            row.put("price", order.get("price"));
            row.put("quantity", order.get("quantity"));
            rows.add(row);
        }
        return rows;
    }

    private static long asLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static List<Map<String, Object>> orderRows(List<Order> orders) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (orders == null) {
            return rows;
        }
        for (Order order : orders) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("orderId", order.getOrderId());
            row.put("t", order.getTimestamp());
            row.put("side", order.getType().name());
            row.put("price", order.getPrice());
            row.put("quantity", order.getQuantity());
            rows.add(row);
        }
        return rows;
    }

    private static List<Map<String, Object>> positionRows(List<Position> positions) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (positions == null) {
            return rows;
        }
        for (Position position : positions) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("orderId", position.getOrderId());
            row.put("price", position.getPrice());
            row.put("quantity", position.getQuantity());
            row.put("buyFee", position.getBuyFee());
            row.put("t", position.getTimestamp());
            rows.add(row);
        }
        return rows;
    }

    private static double asDouble(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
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
        private double initialBalance;
        private String feeTemplateId;
        private String feeTemplateName;
        private String feeMode;
        private double feeValue;
        private double addPct;
        private volatile boolean running;
        private Thread worker;
        private PaperLiveSession session;
        private PaperBroker broker;
    }
}
