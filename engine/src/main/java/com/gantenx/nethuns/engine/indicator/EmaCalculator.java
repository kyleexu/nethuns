package com.gantenx.nethuns.engine.indicator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;

public final class EmaCalculator {

    private EmaCalculator() {}

    public static Map<Long, Double> calculate(Map<Long, ?> data, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, Double> emaMap = new TreeMap<Long, Double>();
        if (data == null || data.isEmpty()) {
            return emaMap;
        }

        List<Long> timestamps = new ArrayList<Long>(data.keySet());
        Collections.sort(timestamps);
        if (timestamps.size() < period) {
            return emaMap;
        }

        double sum = 0.0;
        for (int i = 0; i < period; i++) {
            sum += numericValue(data.get(timestamps.get(i)));
        }
        double previousEMA = sum / period;
        emaMap.put(timestamps.get(period - 1), previousEMA);

        double multiplier = 2.0 / (period + 1);
        for (int i = period; i < timestamps.size(); i++) {
            double currentValue = numericValue(data.get(timestamps.get(i)));
            previousEMA = (currentValue - previousEMA) * multiplier + previousEMA;
            emaMap.put(timestamps.get(i), previousEMA);
        }
        return emaMap;
    }

    private static double numericValue(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue();
        }
        if (obj instanceof Candle) {
            return ((Candle) obj).getClose();
        }
        throw new IllegalArgumentException("Unsupported data type");
    }
}
