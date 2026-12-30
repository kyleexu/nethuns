package com.gantenx.nethuns.engine.executor;

import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;

/**
 * 仿真盘在某个信号时点做出的决策，以及对应的成交 bar。
 */
public class PaperDecision {

    private final long signalTime;
    private final long fillTime;
    private final TradingDecision decision;

    public PaperDecision(long signalTime, long fillTime, TradingDecision decision) {
        this.signalTime = signalTime;
        this.fillTime = fillTime;
        this.decision = decision;
    }

    public long getSignalTime() {
        return signalTime;
    }

    public long getFillTime() {
        return fillTime;
    }

    public TradingDecision getDecision() {
        return decision;
    }
}
