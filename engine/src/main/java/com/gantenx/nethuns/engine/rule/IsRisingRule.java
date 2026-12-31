package com.gantenx.nethuns.engine.rule;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the indicator value is strictly higher than the previous bar.
 */
public class IsRisingRule extends AbstractRule {

    private final Indicator<BigDecimal> indicator;
    private List<Long> timestamps;

    public IsRisingRule(Indicator<BigDecimal> indicator) {
        this.indicator = indicator;
        this.timestamps = CollectionUtils.getTimestamps(indicator.getKlineMap());
    }

    @Override
    public void refresh() {
        indicator.refresh();
        this.timestamps = CollectionUtils.getTimestamps(indicator.getKlineMap());
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        boolean satisfied = comparePrevious(timestamp, true);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }

    boolean comparePrevious(long timestamp, boolean rising) {
        int index = Collections.binarySearch(timestamps, timestamp);
        if (index <= 0) {
            return false;
        }
        BigDecimal current = indicator.getValue(timestamp);
        BigDecimal previous = indicator.getValue(timestamps.get(index - 1));
        if (current == null || previous == null) {
            return false;
        }
        return rising ? DecimalUtils.gt(current, previous) : DecimalUtils.lt(current, previous);
    }

    public Indicator<BigDecimal> getIndicator() {
        return indicator;
    }
}
