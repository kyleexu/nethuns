package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

import lombok.Getter;

/**
 * 比较回测和仿真盘的信号、订单和期末资金。
 */
public final class SignalConsistency {

    private SignalConsistency() {}

    public static Report compare(List<ExecutionDecision> backtestDecisions, TradeRecord backtestRecord,
            PaperResult paperResult) {
        return compare(backtestDecisions, backtestRecord, paperResult.getDecisions(), paperResult.getTradeRecord());
    }

    public static Report compare(List<ExecutionDecision> backtestDecisions, TradeRecord backtestRecord,
            List<ExecutionDecision> paperDecisions, TradeRecord paperRecord) {
        List<String> mismatches = new ArrayList<>();
        if (backtestDecisions.size() != paperDecisions.size()) {
            mismatches.add(String.format("decision count backtest=%d paper=%d", backtestDecisions.size(),
                    paperDecisions.size()));
        }
        int decisionLimit = Math.min(backtestDecisions.size(), paperDecisions.size());
        for (int i = 0; i < decisionLimit; i++) {
            ExecutionDecision left = backtestDecisions.get(i);
            ExecutionDecision right = paperDecisions.get(i);
            if (left.getSignalTime() != right.getSignalTime() || left.getFillTime() != right.getFillTime()
                    || !sameDecision(left.getDecision(), right.getDecision())) {
                mismatches.add(String.format("decision[%d] backtest=%s/%s paper=%s/%s", i, left.getSignalTime(),
                        left.getDecision(), right.getSignalTime(), right.getDecision()));
            }
        }

        List<Order> backtestOrders = backtestRecord.getOrders();
        List<Order> paperOrders = paperRecord.getOrders();
        if (backtestOrders.size() != paperOrders.size()) {
            mismatches.add(String.format("order count backtest=%d paper=%d", backtestOrders.size(), paperOrders.size()));
        }
        int orderLimit = Math.min(backtestOrders.size(), paperOrders.size());
        for (int i = 0; i < orderLimit; i++) {
            Order left = backtestOrders.get(i);
            Order right = paperOrders.get(i);
            if (left.getTimestamp() != right.getTimestamp() || left.getType() != right.getType()
                    || !DecimalUtils.near(left.getPrice(), right.getPrice(), DecimalUtils.EPSILON)
                    || !DecimalUtils.near(left.getQuantity(), right.getQuantity(), DecimalUtils.EPSILON)) {
                mismatches.add(String.format("order[%d] backtest=%s paper=%s", i, left, right));
            }
        }

        if (!DecimalUtils.near(backtestRecord.getBalance(), paperRecord.getBalance(), DecimalUtils.EPSILON)) {
            mismatches.add(String.format("final balance backtest=%s paper=%s",
                    DecimalUtils.plain(backtestRecord.getBalance()), DecimalUtils.plain(paperRecord.getBalance())));
        }
        return new Report(mismatches);
    }

    private static boolean sameDecision(TradingDecision left, TradingDecision right) {
        if (left.getAction() != right.getAction()) {
            return false;
        }
        if (left.getProportion() != right.getProportion()) {
            return false;
        }
        String leftReason = left.getReason() == null ? "" : left.getReason();
        String rightReason = right.getReason() == null ? "" : right.getReason();
        return leftReason.equals(rightReason);
    }

    @Getter
    public static class Report {
        private final List<String> mismatches;

        public Report(List<String> mismatches) {
            this.mismatches = mismatches;
        }

        public boolean isConsistent() {
            return mismatches.isEmpty();
        }
    }
}
