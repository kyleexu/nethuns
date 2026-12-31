package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the first indicator is less than or equal to the second.
 */
public class UnderOrEqualIndicatorRule extends ComparedIndicatorRule {

    public UnderOrEqualIndicatorRule(Indicator<BigDecimal> indicator, BigDecimal threshold) {
        super(indicator, threshold);
    }

    public UnderOrEqualIndicatorRule(Indicator<BigDecimal> first, Indicator<BigDecimal> second) {
        super(first, second);
    }

    @Override
    boolean compare(BigDecimal left, BigDecimal right) {
        return DecimalUtils.le(left, right);
    }
}
