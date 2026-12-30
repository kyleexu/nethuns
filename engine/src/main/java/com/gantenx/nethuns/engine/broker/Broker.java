package com.gantenx.nethuns.engine.broker;

import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 经纪商接口。策略只产生意图，成交由具体 Broker 完成。
 */
public interface Broker {

    boolean hasNext();

    long next();

    AccountSnapshot snapshot(Symbol symbol);

    void buy(Symbol symbol, Proportion proportion);

    void sell(Symbol symbol, Proportion proportion);

    double getBalance();

    TradeRecord exit();
}
