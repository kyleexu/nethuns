package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the indicator value is strictly lower than the previous bar.
 */
public class IsFallingRule extends IsRisingRule {

    public IsFallingRule(Indicator<BigDecimal> indicator) {
        super(indicator);
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        boolean satisfied = comparePrevious(timestamp, false);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }
}
