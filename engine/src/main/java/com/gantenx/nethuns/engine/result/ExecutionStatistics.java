package com.gantenx.nethuns.engine.result;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;

import lombok.Getter;

/**
 * 执行统计信息
 * 记录交易执行过程中的各种统计数据
 */
public class ExecutionStatistics {

    private long startTime = 0;
    private long endTime = 0;
    @Getter
    private int timeSteps = 0;
    @Getter
    private int tradeCount = 0;
    @Getter
    private int buyDecisions = 0;
    @Getter
    private int sellDecisions = 0;
    @Getter
    private int holdDecisions = 0;
    @Getter
    private int errorCount = 0;

    private final List<Exception> errors = new ArrayList<>();
    private final List<TradingDecision> decisions = new ArrayList<>();

    /**
     * 开始执行
     */
    public void startExecution() {
        this.startTime = System.currentTimeMillis();
    }

    /**
     * 结束执行
     */
    public void endExecution() {
        this.endTime = System.currentTimeMillis();
    }

    /**
     * 记录决策
     */
    public void recordDecision(TradingDecision decision) {
        decisions.add(decision);

        if (decision.isBuy()) {
            buyDecisions++;
        } else if (decision.isSell()) {
            sellDecisions++;
        } else {
            holdDecisions++;
        }
    }

    /**
     * 记录错误
     */
    public void recordError(Exception error) {
        errors.add(error);
        errorCount++;
    }

    /**
     * 记录决策错误
     */
    public void recordDecisionError(Exception error) {
        recordError(error);
    }

    /**
     * 增加时间步数
     */
    public void incrementTimeStep() {
        timeSteps++;
    }

    /**
     * 增加交易次数
     */
    public void incrementTradeCount() {
        tradeCount++;
    }

    public long getExecutionDuration() {
        if (startTime == 0)
            return 0;
        return (endTime > 0 ? endTime : System.currentTimeMillis()) - startTime;
    }

    public int getTotalDecisions() {
        return buyDecisions + sellDecisions + holdDecisions;
    }

    public List<Exception> getErrors() {
        return new ArrayList<>(errors);
    }

    public List<TradingDecision> getDecisions() {
        return new ArrayList<>(decisions);
    }

    /**
     * 获取交易成功率
     */
    public BigDecimal getTradeSuccessRate() {
        int totalActionDecisions = buyDecisions + sellDecisions;
        return totalActionDecisions > 0 ? DecimalUtils.divide(DecimalUtils.of(tradeCount), DecimalUtils.of(totalActionDecisions))
                : DecimalUtils.ZERO;
    }

    /**
     * 获取决策分布
     */
    public String getDecisionDistribution() {
        int total = getTotalDecisions();
        if (total == 0) {
            return "No decisions recorded";
        }

        return String.format("Buy: %d (%s%%), Sell: %d (%s%%), Hold: %d (%s%%)", buyDecisions,
                DecimalUtils.plain(DecimalUtils.percent(DecimalUtils.of(buyDecisions), DecimalUtils.of(total))), sellDecisions,
                DecimalUtils.plain(DecimalUtils.percent(DecimalUtils.of(sellDecisions), DecimalUtils.of(total))), holdDecisions,
                DecimalUtils.plain(DecimalUtils.percent(DecimalUtils.of(holdDecisions), DecimalUtils.of(total))));
    }

    @Override
    public String toString() {
        return String.format(
                "ExecutionStatistics{duration=%dms, timeSteps=%d, trades=%d, "
                        + "decisions=[buy=%d, sell=%d, hold=%d], errors=%d, successRate=%s%%}",
                getExecutionDuration(), timeSteps, tradeCount, buyDecisions, sellDecisions, holdDecisions, errorCount,
                DecimalUtils.plain(DecimalUtils.multiply(getTradeSuccessRate(), DecimalUtils.HUNDRED)));
    }
}
