package com.gantenx.nethuns.engine.broker;

import java.util.List;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.TradeEngine;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

/**
 * 仿真经纪商：使用本地账本按当前行情模拟成交，不向交易所下单。
 */
@Slf4j
public class PaperBroker implements Broker {

    private final TradeEngine engine;
    private boolean started;

    public PaperBroker() {
        this(new TradingConfig());
    }

    public PaperBroker(TradingConfig config) {
        this.engine = new TradeEngine(config);
    }

    /**
     * 推进到一根新的行情 bar，后续买卖按该 bar 开盘价成交。
     */
    public long advance(Symbol symbol, Candle candle) {
        long timestamp = engine.advance(symbol, candle);
        started = true;
        log.info("PAPER bar symbol={} time={} open={} close={}", symbol, timestamp, candle.getOpen(), candle.getClose());
        return timestamp;
    }

    public boolean isStarted() {
        return started;
    }

    @Override
    public boolean hasNext() {
        return engine.hasNext();
    }

    @Override
    public long next() {
        throw new UnsupportedOperationException("PaperBroker advances with market bars");
    }

    @Override
    public AccountSnapshot snapshot(Symbol symbol) {
        List<Position> positions = engine.getPositions(symbol);
        return new AccountSnapshot(engine.getBalance(), symbol, engine.getQuantity(symbol), engine.getCurrentPrice(symbol),
                positions);
    }

    @Override
    public void buy(Symbol symbol, Proportion proportion) {
        double before = engine.getQuantity(symbol);
        engine.buy(symbol, proportion);
        logFill("BUY", symbol, before);
    }

    @Override
    public void sell(Symbol symbol, Proportion proportion) {
        double before = engine.getQuantity(symbol);
        engine.sell(symbol, proportion);
        logFill("SELL", symbol, before);
    }

    @Override
    public double getBalance() {
        return engine.getBalance();
    }

    @Override
    public TradeRecord exit() {
        return engine.exit();
    }

    private void logFill(String side, Symbol symbol, double quantityBefore) {
        log.info("PAPER fill side={} symbol={} qtyBefore={} qtyNow={} price={} balance={}", side, symbol, quantityBefore,
                engine.getQuantity(symbol), engine.getCurrentPrice(symbol), engine.getBalance());
    }
}
