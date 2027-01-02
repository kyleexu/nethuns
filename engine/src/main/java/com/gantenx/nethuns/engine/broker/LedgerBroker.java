package com.gantenx.nethuns.engine.broker;

import java.math.BigDecimal;
import java.util.List;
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
 */
public class LedgerBroker implements Broker {

    private final AccountLedger ledger;

    public LedgerBroker(TradingConfig config) {
        this.ledger = new AccountLedger(config == null ? new TradingConfig() : config);
    }

    @Override
    public long advance(Symbol symbol, Candle candle) {
        return ledger.advance(symbol, candle);
    }

    @Override
    public AccountSnapshot snapshot(Symbol symbol) {
        List<Position> positions = ledger.getPositions(symbol);
        return new AccountSnapshot(ledger.getBalance(), symbol, ledger.getQuantity(symbol), ledger.getCurrentPrice(symbol),
                positions);
    }

    @Override
    public void buy(Symbol symbol, Proportion proportion) {
        ledger.buy(symbol, proportion);
    }

    @Override
    public void sell(Symbol symbol, Proportion proportion) {
        ledger.sell(symbol, proportion);
    }

    @Override
    public BigDecimal getBalance() {
        return ledger.getBalance();
    }

    @Override
    public BigDecimal currentQuantity(Symbol symbol) {
        return ledger.getQuantity(symbol);
    }

    @Override
    public List<Position> currentPositions(Symbol symbol) {
        return ledger.getPositions(symbol);
    }

    @Override
    public List<Order> currentOrders() {
        return ledger.getOrders();
    }

    @Override
    public List<Trade> currentTrades() {
        return ledger.getTrades();
    }

    @Override
    public BigDecimal getTotalFees() {
        return ledger.getTotalFees();
    }

    @Override
    public TradeRecord stop(Symbol symbol) {
        TradeRecord record = ledger.exportRecord();
        BigDecimal cash = DecimalUtils.nz(ledger.getBalance());
        BigDecimal quantity = DecimalUtils.nz(ledger.getQuantity(symbol));
        BigDecimal stopPrice = DecimalUtils.ZERO;
        BigDecimal positionValue = DecimalUtils.ZERO;
        BigDecimal estimatedCloseFee = DecimalUtils.ZERO;
        BigDecimal cost = DecimalUtils.ZERO;
        try {
            stopPrice = ledger.getCurrentClose(symbol);
        } catch (RuntimeException ignored) {
            stopPrice = DecimalUtils.ZERO;
        }
        if (DecimalUtils.isPositive(quantity) && DecimalUtils.isPositive(stopPrice)) {
            positionValue = DecimalUtils.multiply(quantity, stopPrice);
            estimatedCloseFee = ledger.estimateFee(quantity, stopPrice);
            for (Position position : ledger.getPositions(symbol)) {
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
        return ledger.exit();
    }
}
