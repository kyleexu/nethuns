package com.gantenx.nethuns.execution;

/**
 * 执行源。回测走历史 K 线，其余执行源按新到的行情 bar 推进。
 */
public enum ExecutionSource {
    BACKTEST,
    PAPER,
    BINANCE,
    FUTU;

    public boolean isBarDriven() {
        return this != BACKTEST;
    }

    public static ExecutionSource from(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Execution source is required");
        }
        try {
            return ExecutionSource.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown execution source: " + raw
                    + ". Use backtest, paper, binance or futu.", e);
        }
    }
}
