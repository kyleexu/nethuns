package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class SmaCalculator {

    private SmaCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, Candle> klineMap, int period) {
        return calculate(IndicatorSupport.closeSeries(klineMap), CollectionUtils.getTimestamps(klineMap), period);
    }

    static Map<Long, BigDecimal> calculate(Map<Long, BigDecimal> series, List<Long> timestamps, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (series == null || timestamps == null || timestamps.size() < period) {
            return result;
        }

        for (int i = period - 1; i < timestamps.size(); i++) {
            BigDecimal sum = DecimalUtils.ZERO;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                BigDecimal value = series.get(timestamps.get(j));
                if (value == null) {
                    complete = false;
                    break;
                }
                sum = DecimalUtils.add(sum, value);
            }
            if (complete) {
                result.put(timestamps.get(i), DecimalUtils.divide(sum, period));
            }
        }
        return result;
    }
}
