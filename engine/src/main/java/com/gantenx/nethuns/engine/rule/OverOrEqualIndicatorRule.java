package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is greater than or equal to the second.
 */
public class OverOrEqualIndicatorRule extends ComparedIndicatorRule {

    public OverOrEqualIndicatorRule(Indicator<BigDecimal> indicator, BigDecimal threshold) {
        super(indicator, threshold);
    }

    public OverOrEqualIndicatorRule(Indicator<BigDecimal> first, Indicator<BigDecimal> second) {
        super(first, second);
    }

    @Override
    boolean compare(BigDecimal left, BigDecimal right) {
        return DecimalUtils.ge(left, right);
    }
}
