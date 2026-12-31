package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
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

    static Map<Long, BigDecimal> closeSeries(Map<Long, Candle> klineMap) {
        Map<Long, BigDecimal> series = new TreeMap<Long, BigDecimal>();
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

    static Map<Long, BigDecimal> valuesOf(Indicator<BigDecimal> indicator) {
        Map<Long, BigDecimal> series = new TreeMap<Long, BigDecimal>();
        if (indicator == null || indicator.getKlineMap() == null) {
            return series;
        }
        for (Long timestamp : CollectionUtils.getTimestamps(indicator.getKlineMap())) {
            BigDecimal value = indicator.getValue(timestamp);
            if (value != null) {
                series.put(timestamp, value);
            }
        }
        return series;
    }
}
