package com.gantenx.nethuns.paper;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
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
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.execution.ExecutionSource;
import com.gantenx.nethuns.execution.paper.PaperBroker;
import com.gantenx.nethuns.strategy.SavedStrategy;
import com.gantenx.nethuns.strategy.StrategyService;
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
    private final AtomicBoolean running = new AtomicBoolean(false);

    private Thread worker;
    private PaperLiveSession session;
    private PaperBroker broker;
    private Symbol symbol = Symbol.QQQUSD;
    private String strategyId;
    private String strategyName;
    private long pollSeconds = DEFAULT_POLL_SECONDS;
    private long startedAt;

    public PaperSessionService(MarketData marketData, PaperSessionRepository repository, SymbolCatalog symbols,
            StrategyService strategies) {
        this.marketData = marketData;
        this.repository = repository;
        this.symbols = symbols;
        this.strategies = strategies;
    }

    @PostConstruct
    public void restore() {
        repository.markStopped();
    }

    public synchronized Map<String, Object> start(String rawSymbol, String rawStrategyId, Long rawPollSeconds) {
        if (running.get()) {
            throw new IllegalStateException("paper session is already running");
        }
        if (rawStrategyId == null || rawStrategyId.trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        SavedStrategy saved = strategies.get(rawStrategyId.trim());
        this.strategyId = saved.getId();
        this.strategyName = saved.getName();
        this.symbol = rawSymbol == null || rawSymbol.trim().isEmpty() ? symbols.requireMarketSymbol("QQQUSD")
                : symbols.requireMarketSymbol(rawSymbol);
        symbols.requirePeriod(this.symbol.name(), "1d");
        this.pollSeconds = rawPollSeconds == null || rawPollSeconds <= 0 ? DEFAULT_POLL_SECONDS : rawPollSeconds;
        final Map<Long, Candle> liveBars = new TreeMap<Long, Candle>(fetchCompletedDailyBars());
        if (liveBars.isEmpty()) {
            throw new IllegalStateException("No completed daily bars available for paper live session");
        }
        BacktestRequest request = new BacktestRequest();
        request.setStrategyId(saved.getId());
        strategies.applyTo(request);
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(request, config);
        final CompiledStrategy compiled = StrategyCompiler.compile(request, liveBars, config);
        this.broker = (PaperBroker) BrokerFactory.createBarDriven(ExecutionSource.PAPER);
        PaperRuntime runtime = new PaperRuntime(symbol, compiled.getStrategy(), config, broker);
        this.session = new PaperLiveSession(runtime, liveBars, new Runnable() {
            @Override
            public void run() {
                compiled.refresh();
            }
        });
        session.warmup();
        this.startedAt = System.currentTimeMillis();
        persist("RUNNING");
        running.set(true);
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "paper-live-session");
        worker.setDaemon(true);
        worker.start();
        return status();
    }

    public synchronized Map<String, Object> stop() {
        running.set(false);
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
        persist("STOPPED");
        repository.markStopped();
        return status();
    }

    public Map<String, Object> status() {
        if (running.get() && broker != null && session != null) {
            return liveSnapshot("RUNNING");
        }
        Map<String, Object> stored = repository.load();
        if (stored != null) {
            if ("RUNNING".equals(stored.get("status"))) {
                stored.put("status", "STOPPED");
            }
            return stored;
        }
        Map<String, Object> empty = new LinkedHashMap<String, Object>();
        empty.put("status", "STOPPED");
        empty.put("symbol", symbol.name());
        empty.put("strategyId", strategyId);
        empty.put("strategyName", strategyName);
        empty.put("orders", new ArrayList<Object>());
        empty.put("positions", new ArrayList<Object>());
        return empty;
    }

    private void loop() {
        while (running.get()) {
            try {
                Thread.sleep(pollSeconds * 1000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (!running.get()) {
                break;
            }
            try {
                session.ingest(fetchCompletedDailyBars());
                persist("RUNNING");
            } catch (RuntimeException e) {
                log.warn("PAPER live poll failed, will retry: {}", e.getMessage());
            }
        }
    }

    private void persist(String status) {
        if (broker == null || session == null) {
            return;
        }
        AccountSnapshot snapshot = broker.snapshot(symbol);
        repository.saveSnapshot(status, symbol, strategyId, pollSeconds, broker.getBalance(),
                broker.currentQuantity(symbol), snapshot.getCurrentPrice(symbol), session.getLastTimestamp(), startedAt,
                broker.currentOrders(), broker.currentPositions(symbol));
    }

    private Map<String, Object> liveSnapshot(String status) {
        AccountSnapshot snapshot = broker.snapshot(symbol);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("id", PaperSessionRepository.DEFAULT_ID);
        body.put("status", status);
        body.put("symbol", symbol.name());
        body.put("strategyId", strategyId);
        body.put("strategyName", strategyName);
        body.put("pollSeconds", pollSeconds);
        body.put("balance", broker.getBalance());
        body.put("quantity", broker.currentQuantity(symbol));
        body.put("lastPrice", snapshot.getCurrentPrice(symbol));
        body.put("lastTimestamp", session.getLastTimestamp());
        body.put("startedAt", startedAt);
        body.put("updatedAt", System.currentTimeMillis());
        body.put("orders", orderRows(broker.currentOrders()));
        body.put("positions", positionRows(broker.currentPositions(symbol)));
        return body;
    }

    private Map<Long, Candle> fetchCompletedDailyBars() {
        long end = System.currentTimeMillis();
        long start = end - LIVE_LOOKBACK_DAYS * 24L * 3600 * 1000;
        return completedDailyBars(marketData.getKLineMap(symbol, Period.D_1, start, end));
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

    @PreDestroy
    public void shutdown() {
        stop();
    }
}
