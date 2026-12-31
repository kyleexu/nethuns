package com.gantenx.nethuns.engine.indicator;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;

public final class SmaCalculator {

    private SmaCalculator() {}

    public static Map<Long, Double> calculate(Map<Long, Candle> klineMap, int period) {
        return calculate(IndicatorSupport.closeSeries(klineMap), CollectionUtils.getTimestamps(klineMap), period);
    }

    public static Map<Long, Double> calculateSeries(Map<Long, Double> series, int period) {
        return calculate(series, CollectionUtils.getTimestamps(series), period);
    }

    static Map<Long, Double> calculate(Map<Long, Double> series, List<Long> timestamps, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, Double> result = new TreeMap<Long, Double>();
        if (series == null || timestamps == null || timestamps.size() < period) {
            return result;
        }

        for (int i = period - 1; i < timestamps.size(); i++) {
            double sum = 0.0;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                Double value = series.get(timestamps.get(j));
                if (value == null) {
                    complete = false;
                    break;
                }
                sum += value;
            }
            if (complete) {
                result.put(timestamps.get(i), sum / period);
            }
        }
        return result;
    }
}
