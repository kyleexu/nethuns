package com.gantenx.nethuns.engine.rule;

import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Satisfied when the indicator value is strictly higher than the previous bar.
 */
public class IsRisingRule extends AbstractRule {

    private final Indicator<Double> indicator;
    private List<Long> timestamps;

    public IsRisingRule(Indicator<Double> indicator) {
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
        Double current = indicator.getValue(timestamp);
        Double previous = indicator.getValue(timestamps.get(index - 1));
        if (current == null || previous == null) {
            return false;
        }
        return rising ? current > previous : current < previous;
    }

    public Indicator<Double> getIndicator() {
        return indicator;
    }
}
