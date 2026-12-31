package com.gantenx.nethuns.engine.rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;

/**
 * Satisfied only on the bar where the inner rule first becomes true.
 * If the first bar is already true, that bar counts as the rising edge.
 */
public class RisingEdgeRule extends AbstractRule {

    private final Rule inner;
    private final Map<Long, Candle> klineMap;

    public RisingEdgeRule(Rule inner, Map<Long, Candle> klineMap) {
        if (inner == null) {
            throw new IllegalArgumentException("inner rule is required");
        }
        if (klineMap == null) {
            throw new IllegalArgumentException("kline map is required");
        }
        this.inner = inner;
        this.klineMap = klineMap;
    }

    @Override
    public void refresh() {
        inner.refresh();
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        if (!inner.isSatisfied(timestamp)) {
            traceIsSatisfied(timestamp, false);
            return false;
        }
        Long previous = previousTimestamp(timestamp);
        boolean satisfied = previous == null || !inner.isSatisfied(previous);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }

    public Rule getInner() {
        return inner;
    }

    private Long previousTimestamp(long timestamp) {
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        Collections.sort(timestamps);
        int index = Collections.binarySearch(timestamps, timestamp);
        if (index <= 0) {
            return null;
        }
        return timestamps.get(index - 1);
    }
}
