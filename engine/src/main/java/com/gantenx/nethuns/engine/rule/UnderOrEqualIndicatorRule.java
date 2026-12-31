package com.gantenx.nethuns.engine.rule;

import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is less than or equal to the second.
 */
public class UnderOrEqualIndicatorRule extends ComparedIndicatorRule {

    public UnderOrEqualIndicatorRule(Indicator<Double> indicator, Double threshold) {
        super(indicator, threshold);
    }

    public UnderOrEqualIndicatorRule(Indicator<Double> first, Indicator<Double> second) {
        super(first, second);
    }

    @Override
    boolean compare(double left, double right) {
        return left <= right;
    }
}
