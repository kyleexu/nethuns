package com.gantenx.nethuns.engine.rule;

import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

abstract class ComparedIndicatorRule extends AbstractRule {

    private final Indicator<Double> first;
    private final Indicator<Double> second;

    ComparedIndicatorRule(Indicator<Double> indicator, Double threshold) {
        this(indicator, new ConstantIndicator<Double>(indicator.getKlineMap(), threshold));
    }

    ComparedIndicatorRule(Indicator<Double> first, Indicator<Double> second) {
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
        Double left = first.getValue(timestamp);
        Double right = second.getValue(timestamp);
        boolean satisfied = left != null && right != null && compare(left, right);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }

    public Indicator<Double> getFirst() {
        return first;
    }

    public Indicator<Double> getSecond() {
        return second;
    }

    abstract boolean compare(double left, double right);
}
