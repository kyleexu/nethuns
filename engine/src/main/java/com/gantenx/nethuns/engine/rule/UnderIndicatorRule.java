package com.gantenx.nethuns.engine.rule;

import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is strictly less than the second.
 */
public class UnderIndicatorRule extends ComparedIndicatorRule {

    public UnderIndicatorRule(Indicator<Double> indicator, Double threshold) {
        super(indicator, threshold);
    }

    public UnderIndicatorRule(Indicator<Double> first, Indicator<Double> second) {
        super(first, second);
    }

    @Override
    boolean compare(double left, double right) {
        return left < right;
    }
}
