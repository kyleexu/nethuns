package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.Decimal;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is strictly greater than the second.
 */
public class OverIndicatorRule extends ComparedIndicatorRule {

    public OverIndicatorRule(Indicator<BigDecimal> indicator, BigDecimal threshold) {
        super(indicator, threshold);
    }

    public OverIndicatorRule(Indicator<BigDecimal> first, Indicator<BigDecimal> second) {
        super(first, second);
    }

    @Override
    boolean compare(BigDecimal left, BigDecimal right) {
        return Decimal.gt(left, right);
    }
}
