package com.gantenx.nethuns.engine.result;

import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 执行结果
 * 封装交易执行的完整结果，包括交易记录、统计信息和摘要
 */
public class ExecutionResult {

    private final TradeRecord tradeRecord;
    private final ExecutionStatistics statistics;
    private final boolean successful;

    public ExecutionResult(TradeRecord tradeRecord, ExecutionStatistics statistics) {
        this.tradeRecord = tradeRecord;
        this.statistics = statistics;
        this.successful = (tradeRecord != null && statistics.getErrorCount() == 0);
    }

    public double getProfitLoss() {
        if (tradeRecord == null) {
            return 0.0;
        }
        return tradeRecord.getBalance() - tradeRecord.getInitialBalance();
    }

    public double getReturnRate() {
        if (tradeRecord == null || tradeRecord.getInitialBalance() <= 0) {
            return 0.0;
        }
        return (getProfitLoss() / tradeRecord.getInitialBalance()) * 100;
    }

    @Override
    public String toString() {
        return String.format("ExecutionResult{successful=%s, profit=%.2f, return=%.2f%%, duration=%dms}", successful,
                getProfitLoss(), getReturnRate(), statistics != null ? statistics.getExecutionDuration() : 0);
    }
}
