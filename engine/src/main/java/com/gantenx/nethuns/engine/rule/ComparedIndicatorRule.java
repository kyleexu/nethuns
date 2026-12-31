package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

abstract class ComparedIndicatorRule extends AbstractRule {

    private final Indicator<BigDecimal> first;
    private final Indicator<BigDecimal> second;

    ComparedIndicatorRule(Indicator<BigDecimal> indicator, BigDecimal threshold) {
        this(indicator, new ConstantIndicator<BigDecimal>(indicator.getKlineMap(), threshold));
    }

    ComparedIndicatorRule(Indicator<BigDecimal> first, Indicator<BigDecimal> second) {
        this.first = first;
        this.second = second;
    }

    @Override
    public void refresh() {
        first.refresh();
        second.refresh();
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        BigDecimal left = first.getValue(timestamp);
        BigDecimal right = second.getValue(timestamp);
        boolean satisfied = left != null && right != null && compare(left, right);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }

    public Indicator<BigDecimal> getFirst() {
        return first;
    }

    public Indicator<BigDecimal> getSecond() {
        return second;
    }

    abstract boolean compare(BigDecimal left, BigDecimal right);
}
