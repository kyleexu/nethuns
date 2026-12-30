package com.gantenx.nethuns.engine.executor.strategy;

import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;

/**
 * 交易策略接口。
 * 策略只根据账户快照做决策，不直接下单。
 */
public interface TradingStrategy {

    String getName();

    TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp);

    default void initialize(AccountSnapshot account, Symbol symbol) {}

    default void cleanup(AccountSnapshot account, Symbol symbol) {}

    default boolean supportsMultipleSymbols() {
        return false;
    }

    default String getDescription() {
        return "Trading strategy: " + getName();
    }
}
