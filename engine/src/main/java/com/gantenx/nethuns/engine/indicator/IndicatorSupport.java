package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

final class IndicatorSupport {

    private IndicatorSupport() {}

    static int requirePeriod(int period) {
        if (period < 1) {
            throw new IllegalArgumentException("period must be >= 1");
        }
        return period;
    }

    static Map<Long, Double> closeSeries(Map<Long, Candle> klineMap) {
        Map<Long, Double> series = new TreeMap<Long, Double>();
        if (klineMap == null) {
            return series;
        }
        for (Long timestamp : CollectionUtils.getTimestamps(klineMap)) {
            Candle candle = klineMap.get(timestamp);
            if (candle != null) {
                series.put(timestamp, candle.getClose());
            }
        }
        return series;
    }

    static Map<Long, Double> valuesOf(Indicator<Double> indicator) {
        Map<Long, Double> series = new TreeMap<Long, Double>();
        if (indicator == null || indicator.getKlineMap() == null) {
            return series;
        }
        for (Long timestamp : CollectionUtils.getTimestamps(indicator.getKlineMap())) {
            Double value = indicator.getValue(timestamp);
            if (value != null) {
                series.put(timestamp, value);
            }
        }
        return series;
    }
}
