package com.gantenx.nethuns.engine.executor;

import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;

import lombok.Getter;

/**
 * 某个信号时点做出的决策，以及对应的成交 bar。
 */
@Getter
public class ExecutionDecision {

    private final long signalTime;
    private final long fillTime;
    private final TradingDecision decision;

    public ExecutionDecision(long signalTime, long fillTime, TradingDecision decision) {
        this.signalTime = signalTime;
        this.fillTime = fillTime;
        this.decision = decision;
    }

}
