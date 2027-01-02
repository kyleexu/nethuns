package com.gantenx.nethuns.execution.paper;

import java.math.BigDecimal;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.AccountLedger;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 仿真执行：使用本地账本按当前行情模拟成交，不向交易所或券商下单。
 */
@Slf4j
public class PaperBroker implements Broker {

    private final AccountLedger engine;
    @Getter
    private boolean started;

    public PaperBroker(TradingConfig config) {
        this.engine = new AccountLedger(config);
    }

    @Override
    public long advance(Symbol symbol, Candle candle) {
        long timestamp = engine.advance(symbol, candle);
        started = true;
        log.info("PAPER bar symbol={} time={} open={} close={}", symbol, timestamp, candle.getOpen(), candle.getClose());
        return timestamp;
    }

    @Override
    public boolean hasNext() {
        return false;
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
        BigDecimal before = engine.getQuantity(symbol);
        engine.buy(symbol, proportion);
        logFill("BUY", symbol, before);
    }

    @Override
    public void sell(Symbol symbol, Proportion proportion) {
        BigDecimal before = engine.getQuantity(symbol);
        engine.sell(symbol, proportion);
        logFill("SELL", symbol, before);
    }

    @Override
    public BigDecimal getBalance() {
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

    private void logFill(String side, Symbol symbol, BigDecimal quantityBefore) {
        log.info("PAPER fill side={} symbol={} qtyBefore={} qtyNow={} price={} balance={}", side, symbol, quantityBefore,
                engine.getQuantity(symbol), engine.getCurrentPrice(symbol), engine.getBalance());
    }
}
