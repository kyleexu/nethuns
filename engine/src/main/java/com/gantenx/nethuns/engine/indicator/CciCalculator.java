package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class CciCalculator {

    private static final BigDecimal FACTOR = DecimalUtils.of("0.015");

    private CciCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (klineMap == null || klineMap.size() < period) {
            return result;
        }
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        BigDecimal[] typical = new BigDecimal[timestamps.size()];
        for (int i = 0; i < timestamps.size(); i++) {
            typical[i] = typicalPrice(klineMap.get(timestamps.get(i)));
        }
        for (int i = period - 1; i < timestamps.size(); i++) {
            BigDecimal sum = DecimalUtils.ZERO;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                if (typical[j] == null) {
                    complete = false;
                    break;
                }
                sum = DecimalUtils.add(sum, typical[j]);
            }
            if (!complete) {
                continue;
            }
            BigDecimal average = DecimalUtils.divide(sum, period);
            BigDecimal deviation = DecimalUtils.ZERO;
            for (int j = i - period + 1; j <= i; j++) {
                deviation = DecimalUtils.add(deviation, DecimalUtils.abs(DecimalUtils.subtract(typical[j], average)));
            }
            BigDecimal meanDeviation = DecimalUtils.divide(deviation, period);
            if (DecimalUtils.isZero(meanDeviation)) {
                result.put(timestamps.get(i), DecimalUtils.ZERO);
                continue;
            }
            BigDecimal cci = DecimalUtils.divide(DecimalUtils.subtract(typical[i], average),
                    DecimalUtils.multiply(FACTOR, meanDeviation));
            result.put(timestamps.get(i), cci);
        }
        return result;
    }

    private static BigDecimal typicalPrice(Candle candle) {
        if (candle == null || candle.getHigh() == null || candle.getLow() == null || candle.getClose() == null) {
            return null;
        }
        return DecimalUtils.divide(
                DecimalUtils.add(DecimalUtils.add(candle.getHigh(), candle.getLow()), candle.getClose()), 3);
    }
}
