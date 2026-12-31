package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class AtrCalculator {

    private AtrCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (klineMap == null || klineMap.size() < period) {
            return result;
        }

        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        BigDecimal[] trueRanges = new BigDecimal[timestamps.size()];
        for (int i = 0; i < timestamps.size(); i++) {
            Candle candle = klineMap.get(timestamps.get(i));
            if (candle == null) {
                return result;
            }
            if (i == 0) {
                trueRanges[i] = DecimalUtils.subtract(candle.getHigh(), candle.getLow());
            } else {
                Candle previous = klineMap.get(timestamps.get(i - 1));
                trueRanges[i] = trueRange(candle, previous.getClose());
            }
        }

        BigDecimal sum = DecimalUtils.ZERO;
        for (int i = 0; i < period; i++) {
            sum = DecimalUtils.add(sum, trueRanges[i]);
        }
        BigDecimal atr = DecimalUtils.divide(sum, period);
        result.put(timestamps.get(period - 1), atr);

        for (int i = period; i < timestamps.size(); i++) {
            atr = DecimalUtils.divide(DecimalUtils.add(DecimalUtils.multiply(atr, DecimalUtils.of(period - 1)), trueRanges[i]), period);
            result.put(timestamps.get(i), atr);
        }
        return result;
    }

    static BigDecimal trueRange(Candle candle, BigDecimal previousClose) {
        BigDecimal highLow = DecimalUtils.subtract(candle.getHigh(), candle.getLow());
        BigDecimal highClose = DecimalUtils.abs(DecimalUtils.subtract(candle.getHigh(), previousClose));
        BigDecimal lowClose = DecimalUtils.abs(DecimalUtils.subtract(candle.getLow(), previousClose));
        return DecimalUtils.max(highLow, DecimalUtils.max(highClose, lowClose));
    }
}
