package com.gantenx.nethuns.engine.indicator;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;

public final class AtrCalculator {

    private AtrCalculator() {}

    public static Map<Long, Double> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, Double> result = new TreeMap<Long, Double>();
        if (klineMap == null || klineMap.size() < period) {
            return result;
        }

        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        double[] trueRanges = new double[timestamps.size()];
        for (int i = 0; i < timestamps.size(); i++) {
            Candle candle = klineMap.get(timestamps.get(i));
            if (candle == null) {
                return result;
            }
            if (i == 0) {
                trueRanges[i] = candle.getHigh() - candle.getLow();
            } else {
                Candle previous = klineMap.get(timestamps.get(i - 1));
                trueRanges[i] = trueRange(candle, previous.getClose());
            }
        }

        double sum = 0.0;
        for (int i = 0; i < period; i++) {
            sum += trueRanges[i];
        }
        double atr = sum / period;
        result.put(timestamps.get(period - 1), atr);

        for (int i = period; i < timestamps.size(); i++) {
            atr = ((atr * (period - 1)) + trueRanges[i]) / period;
            result.put(timestamps.get(i), atr);
        }
        return result;
    }

    static double trueRange(Candle candle, double previousClose) {
        double highLow = candle.getHigh() - candle.getLow();
        double highClose = Math.abs(candle.getHigh() - previousClose);
        double lowClose = Math.abs(candle.getLow() - previousClose);
        return Math.max(highLow, Math.max(highClose, lowClose));
    }
}
