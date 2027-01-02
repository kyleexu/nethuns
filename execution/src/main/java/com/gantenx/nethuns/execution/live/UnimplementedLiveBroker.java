package com.gantenx.nethuns.execution.live;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 实盘执行占位。具体交易所或券商下单尚未实现，调用会立即失败，避免误下单。
 */
public abstract class UnimplementedLiveBroker implements Broker {

    private final String venue;

    protected UnimplementedLiveBroker(String venue) {
        this.venue = venue;
    }

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public long next() {
        throw unimplemented();
    }

    @Override
    public long advance(Symbol symbol, Candle candle) {
        throw unimplemented();
    }

    @Override
    public AccountSnapshot snapshot(Symbol symbol) {
        throw unimplemented();
    }

    @Override
    public void buy(Symbol symbol, Proportion proportion) {
        throw unimplemented();
    }

    @Override
    public void sell(Symbol symbol, Proportion proportion) {
        throw unimplemented();
    }

    @Override
    public BigDecimal getBalance() {
        throw unimplemented();
    }

    @Override
    public TradeRecord stop(Symbol symbol) {
        throw unimplemented();
    }

    @Override
    public TradeRecord exit() {
        throw unimplemented();
    }

    private UnsupportedOperationException unimplemented() {
        return new UnsupportedOperationException(venue + " live order execution is not implemented");
    }
}
