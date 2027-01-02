package com.gantenx.nethuns.engine.broker;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.AccountLedger;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 回测经纪商：按当前 K 线开盘价模拟成交。
 * 兼容现有 TradeExecutor 的 hasNext()/next() 循环；内部用空账本 AccountLedger 按 bar advance。
 */
public class SimulatedBroker implements Broker {

    private final AccountLedger engine;
    private final List<Long> timestamps;
    private final Map<Symbol, Map<Long, Candle>> klineMap;
    private int currentIndex = -1;

    public SimulatedBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap) {
        this(timestamps, klineMap, new TradingConfig());
    }

    public SimulatedBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap, TradingConfig config) {
        validateTimestamps(timestamps);
        validateKlineMap(klineMap);
        this.engine = new AccountLedger(config);
        this.timestamps = new ArrayList<>(timestamps);
        this.klineMap = klineMap;
    }

    @Override
    public boolean hasNext() {
        return currentIndex + 1 < timestamps.size();
    }

    @Override
    public long next() {
        if (!hasNext()) {
            throw new IllegalStateException("No more trading periods available");
        }
        currentIndex++;
        long timestamp = timestamps.get(currentIndex);
        for (Map.Entry<Symbol, Map<Long, Candle>> entry : klineMap.entrySet()) {
            Map<Long, Candle> symbolKlines = entry.getValue();
            if (symbolKlines == null) {
                continue;
            }
            Candle candle = symbolKlines.get(timestamp);
            if (candle != null) {
                engine.advance(entry.getKey(), candle);
            }
        }
        return timestamp;
    }

    @Override
    public long advance(Symbol symbol, Candle candle) {
        throw new UnsupportedOperationException("SimulatedBroker advances with historical bars");
    }

    @Override
    public AccountSnapshot snapshot(Symbol symbol) {
        List<Position> positions = engine.getPositions(symbol);
        return new AccountSnapshot(engine.getBalance(), symbol, engine.getQuantity(symbol), engine.getCurrentPrice(symbol),
                positions);
    }

    @Override
    public void buy(Symbol symbol, Proportion proportion) {
        engine.buy(symbol, proportion);
    }

    @Override
    public void sell(Symbol symbol, Proportion proportion) {
        engine.sell(symbol, proportion);
    }

    @Override
    public java.math.BigDecimal getBalance() {
        return engine.getBalance();
    }

    @Override
    public TradeRecord stop(Symbol symbol) {
        return engine.exportRecord();
    }

    @Override
    public TradeRecord exit() {
        return engine.exit();
    }

    private static void validateTimestamps(List<Long> timestamps) {
        if (timestamps == null) {
            throw new IllegalArgumentException("Timestamps cannot be null");
        }
        if (timestamps.isEmpty()) {
            throw new IllegalArgumentException("Timestamps cannot be empty");
        }
        for (int i = 1; i < timestamps.size(); i++) {
            if (timestamps.get(i) <= timestamps.get(i - 1)) {
                throw new IllegalArgumentException("Timestamps must be in ascending order");
            }
        }
    }

    private static void validateKlineMap(Map<Symbol, Map<Long, Candle>> klineMap) {
        if (klineMap == null) {
            throw new IllegalArgumentException("Kline map cannot be null");
        }
        if (klineMap.isEmpty()) {
            throw new IllegalArgumentException("Kline map cannot be empty");
        }
        for (Map.Entry<Symbol, Map<Long, Candle>> entry : klineMap.entrySet()) {
            if (entry.getKey() == null) {
                throw new IllegalArgumentException("Symbol cannot be null in kline map");
            }
            if (entry.getValue() == null || entry.getValue().isEmpty()) {
                throw new IllegalArgumentException("Kline data cannot be null or empty for symbol: " + entry.getKey());
            }
        }
    }
}
