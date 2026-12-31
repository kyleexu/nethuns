package com.gantenx.nethuns.engine.indicator;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;

public final class BollingerCalculator {

    private BollingerCalculator() {}

    public static Map<Long, BollingerDetail> calculate(Map<Long, Candle> klineMap, int period, double multiplier) {
        return calculate(IndicatorSupport.closeSeries(klineMap), CollectionUtils.getTimestamps(klineMap), period,
                multiplier);
    }

    static Map<Long, BollingerDetail> calculate(Map<Long, Double> series, List<Long> timestamps, int period,
            double multiplier) {
        IndicatorSupport.requirePeriod(period);
        if (multiplier <= 0) {
            throw new IllegalArgumentException("multiplier must be > 0");
        }
        Map<Long, BollingerDetail> result = new TreeMap<Long, BollingerDetail>();
        Map<Long, Double> middle = SmaCalculator.calculate(series, timestamps, period);
        if (series == null || timestamps == null) {
            return result;
        }

        for (int i = period - 1; i < timestamps.size(); i++) {
            Long timestamp = timestamps.get(i);
            Double sma = middle.get(timestamp);
            if (sma == null) {
                continue;
            }
            double variance = 0.0;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                Double value = series.get(timestamps.get(j));
                if (value == null) {
                    complete = false;
                    break;
                }
                double delta = value - sma;
                variance += delta * delta;
            }
            if (!complete) {
                continue;
            }
            double stdev = Math.sqrt(variance / period);
            BollingerDetail detail = new BollingerDetail();
            detail.setMiddle(sma);
            detail.setUpper(sma + multiplier * stdev);
            detail.setLower(sma - multiplier * stdev);
            result.put(timestamp, detail);
        }
        return result;
    }
}
