package com.gantenx.nethuns.engine.executor;

/**
 * 任务模式。回测、仿真、实盘都是任务。
 */
public enum TradeMode {
    BACKTEST,
    PAPER,
    LIVE
}
