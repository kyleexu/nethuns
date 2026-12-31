package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is strictly less than the second.
 */
public class UnderIndicatorRule extends ComparedIndicatorRule {

    public UnderIndicatorRule(Indicator<BigDecimal> indicator, BigDecimal threshold) {
        super(indicator, threshold);
    }

    public UnderIndicatorRule(Indicator<BigDecimal> first, Indicator<BigDecimal> second) {
        super(first, second);
    }

    @Override
    boolean compare(BigDecimal left, BigDecimal right) {
        return DecimalUtils.lt(left, right);
    }
}
