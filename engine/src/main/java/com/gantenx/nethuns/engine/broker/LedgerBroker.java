package com.gantenx.nethuns.engine.broker;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.AccountLedger;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 本地账本经纪商：按推进的 K 线开盘价模拟成交。回测和模拟盘共用这一实现。
 * 回测垫片暂时继续暴露 {@code hasNext}/{@code next}，内部对预装历史逐根 {@code advance}。
 */
public class LedgerBroker implements Broker {

    private final AccountLedger engine;
    private final List<Long> timestamps;
    private final Map<Symbol, Map<Long, Candle>> klineMap;
    private int currentIndex = -1;

    public LedgerBroker(TradingConfig config) {
        this(config, null, null);
    }

    public LedgerBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap) {
        this(timestamps, klineMap, new TradingConfig());
    }

    public LedgerBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap, TradingConfig config) {
        this(config == null ? new TradingConfig() : config, timestamps, klineMap);
        validateTimestamps(timestamps);
        validateKlineMap(klineMap);
    }

    private LedgerBroker(TradingConfig config, List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap) {
        this.engine = new AccountLedger(config == null ? new TradingConfig() : config);
        this.timestamps = timestamps == null ? null : new ArrayList<Long>(timestamps);
        this.klineMap = klineMap;
    }

    @Override
    public long advance(Symbol symbol, Candle candle) {
        return engine.advance(symbol, candle);
    }

    @Override
    public boolean hasNext() {
        return timestamps != null && currentIndex + 1 < timestamps.size();
    }

    @Override
    public long next() {
        if (timestamps == null) {
            throw new UnsupportedOperationException("LedgerBroker advances with market bars");
        }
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
                advance(entry.getKey(), candle);
            }
        }
        return timestamp;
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
    public BigDecimal getBalance() {
        return engine.getBalance();
    }

    @Override
    public TradeRecord stop(Symbol symbol) {
        TradeRecord record = engine.exportRecord();
        BigDecimal cash = DecimalUtils.nz(engine.getBalance());
        BigDecimal quantity = DecimalUtils.nz(engine.getQuantity(symbol));
        BigDecimal stopPrice = DecimalUtils.ZERO;
        BigDecimal positionValue = DecimalUtils.ZERO;
        BigDecimal estimatedCloseFee = DecimalUtils.ZERO;
        BigDecimal cost = DecimalUtils.ZERO;
        try {
            stopPrice = engine.getCurrentClose(symbol);
        } catch (RuntimeException ignored) {
            stopPrice = DecimalUtils.ZERO;
        }
        if (DecimalUtils.isPositive(quantity) && DecimalUtils.isPositive(stopPrice)) {
            positionValue = DecimalUtils.multiply(quantity, stopPrice);
            estimatedCloseFee = engine.estimateFee(quantity, stopPrice);
            for (Position position : engine.getPositions(symbol)) {
                cost = DecimalUtils.add(cost, DecimalUtils.multiply(position.getPrice(), position.getQuantity()));
                cost = DecimalUtils.add(cost, DecimalUtils.nz(position.getBuyFee()));
            }
        }
        BigDecimal equity = DecimalUtils.subtract(DecimalUtils.add(cash, positionValue), estimatedCloseFee);
        record.setCash(cash);
        record.setStopPrice(stopPrice);
        record.setQuantity(quantity);
        record.setPositionValue(positionValue);
        record.setEstimatedCloseFee(estimatedCloseFee);
        record.setPaperClosePnl(DecimalUtils.subtract(DecimalUtils.subtract(positionValue, estimatedCloseFee), cost));
        record.setBalance(equity);
        return record;
    }

    @Override
    public TradeRecord exit() {
        return engine.exit();
    }

    public List<Order> currentOrders() {
        return engine.getOrders();
    }

    public List<Trade> currentTrades() {
        return engine.getTrades();
    }

    public BigDecimal getTotalFees() {
        return engine.getTotalFees();
    }

    public List<Position> currentPositions(Symbol symbol) {
        return engine.getPositions(symbol);
    }

    public BigDecimal currentQuantity(Symbol symbol) {
        return engine.getQuantity(symbol);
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
