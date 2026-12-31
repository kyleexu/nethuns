package com.gantenx.nethuns.engine.rule;

import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is strictly greater than the second.
 */
public class OverIndicatorRule extends ComparedIndicatorRule {

    public OverIndicatorRule(Indicator<Double> indicator, Double threshold) {
        super(indicator, threshold);
    }

    public OverIndicatorRule(Indicator<Double> first, Indicator<Double> second) {
        super(first, second);
    }

    @Override
    boolean compare(double left, double right) {
        return left > right;
    }
}
