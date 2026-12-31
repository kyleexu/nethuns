package com.gantenx.nethuns.engine.broker;

import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 执行接口。策略只产生意图，成交由具体 Broker 完成。
 */
public interface Broker {

    boolean hasNext();

    long next();

    /**
     * 推进到一根新的行情 bar。回测执行器使用 {@link #next()}，仿真和实盘执行器使用本方法。
     */
    long advance(Symbol symbol, Candle candle);

    AccountSnapshot snapshot(Symbol symbol);

    void buy(Symbol symbol, Proportion proportion);

    void sell(Symbol symbol, Proportion proportion);

    java.math.BigDecimal getBalance();

    TradeRecord exit();
}
