package com.gantenx.nethuns.engine.rule;

import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is greater than or equal to the second.
 */
public class OverOrEqualIndicatorRule extends ComparedIndicatorRule {

    public OverOrEqualIndicatorRule(Indicator<Double> indicator, Double threshold) {
        super(indicator, threshold);
    }

    public OverOrEqualIndicatorRule(Indicator<Double> first, Indicator<Double> second) {
        super(first, second);
    }

    @Override
    boolean compare(double left, double right) {
        return left >= right;
    }
}
