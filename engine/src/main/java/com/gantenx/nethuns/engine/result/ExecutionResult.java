package com.gantenx.nethuns.engine.result;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 执行结果
 * 封装交易执行的完整结果，包括交易记录、统计信息和摘要
 */
public class ExecutionResult {

    private final TradeRecord tradeRecord;
    private final ExecutionStatistics statistics;
    private final String summary;
    private final boolean successful;

    public ExecutionResult(TradeRecord tradeRecord, ExecutionStatistics statistics, String summary) {
        this.tradeRecord = tradeRecord;
        this.statistics = statistics;
        this.summary = summary;
        this.successful = (tradeRecord != null && statistics.getErrorCount() == 0);
    }

    public ExecutionResult(ExecutionStatistics statistics, String errorMessage) {
        this.tradeRecord = null;
        this.statistics = statistics;
        this.summary = errorMessage;
        this.successful = false;
    }

    // Getters

    public TradeRecord getTradeRecord() {
        return tradeRecord;
    }

    public ExecutionStatistics getStatistics() {
        return statistics;
    }

    public String getSummary() {
        return summary;
    }

    public boolean isSuccessful() {
        return successful;
    }

    /**
     * 获取盈利情况
     */
    public BigDecimal getProfitLoss() {
        if (tradeRecord == null) {
            return DecimalUtils.ZERO;
        }
        return DecimalUtils.subtract(tradeRecord.getBalance(), tradeRecord.getInitialBalance());
    }

    /**
     * 获取收益率
     */
    public BigDecimal getReturnRate() {
        if (tradeRecord == null || DecimalUtils.le(DecimalUtils.nz(tradeRecord.getInitialBalance()), DecimalUtils.ZERO)) {
            return DecimalUtils.ZERO;
        }
        return DecimalUtils.percent(getProfitLoss(), tradeRecord.getInitialBalance());
    }

    /**
     * 是否盈利
     */
    public boolean isProfitable() {
        return DecimalUtils.isPositive(getProfitLoss());
    }

    /**
     * 获取详细报告
     */
    public String getDetailedReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Execution Result ===\n");
        report.append(String.format("Status: %s\n", successful ? "SUCCESS" : "FAILED"));
        report.append(String.format("Summary: %s\n", summary));
        report.append("\n");

        if (tradeRecord != null) {
            report.append("=== Financial Results ===\n");
            report.append(String.format("Initial Balance: %s\n", DecimalUtils.plain(tradeRecord.getInitialBalance())));
            report.append(String.format("Final Balance: %s\n", DecimalUtils.plain(tradeRecord.getBalance())));
            report.append(String.format("Profit/Loss: %s\n", DecimalUtils.plain(getProfitLoss())));
            report.append(String.format("Return Rate: %s%%\n", DecimalUtils.plain(getReturnRate())));
            report.append(String.format("Total Fees: %s\n", DecimalUtils.plain(tradeRecord.getFeeCount())));
            report.append("\n");

            report.append("=== Trading Activity ===\n");
            report.append(String.format("Total Orders: %d\n",
                    tradeRecord.getOrders() != null ? tradeRecord.getOrders().size() : 0));
            report.append(String.format("Total Trades: %d\n",
                    tradeRecord.getRecords() != null ? tradeRecord.getRecords().size() : 0));
        }

        if (statistics != null) {
            report.append("\n");
            report.append("=== Execution Statistics ===\n");
            report.append(String.format("Execution Duration: %dms\n", statistics.getExecutionDuration()));
            report.append(String.format("Time Steps: %d\n", statistics.getTimeSteps()));
            report.append(String.format("Decision Distribution: %s\n", statistics.getDecisionDistribution()));
            report.append(String.format("Trade Success Rate: %s%%\n",
                    DecimalUtils.plain(DecimalUtils.multiply(statistics.getTradeSuccessRate(), DecimalUtils.HUNDRED))));

            if (statistics.getErrorCount() > 0) {
                report.append(String.format("Errors Encountered: %d\n", statistics.getErrorCount()));
            }
        }

        return report.toString();
    }

    @Override
    public String toString() {
        return String.format("ExecutionResult{successful=%s, profit=%s, return=%s%%, duration=%dms}", successful,
                DecimalUtils.plain(getProfitLoss()), DecimalUtils.plain(getReturnRate()),
                statistics != null ? statistics.getExecutionDuration() : 0);
    }
}
