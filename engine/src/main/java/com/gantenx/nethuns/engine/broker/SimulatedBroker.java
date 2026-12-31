package com.gantenx.nethuns.engine.broker;

import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.TradeEngine;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 回测经纪商：按当前 K 线开盘价模拟成交。
 */
public class SimulatedBroker implements Broker {

    private final TradeEngine engine;

    public SimulatedBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap) {
        this(timestamps, klineMap, new TradingConfig());
    }

    public SimulatedBroker(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap, TradingConfig config) {
        this.engine = new TradeEngine(timestamps, klineMap, config);
    }

    @Override
    public boolean hasNext() {
        return engine.hasNext();
    }

    @Override
    public long next() {
        return engine.next();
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
    public TradeRecord exit() {
        return engine.exit();
    }
}
