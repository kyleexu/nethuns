package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class EmaCalculator {

    private EmaCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, ?> data, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> emaMap = new TreeMap<Long, BigDecimal>();
        if (data == null || data.isEmpty()) {
            return emaMap;
        }

        List<Long> timestamps = new ArrayList<Long>(data.keySet());
        Collections.sort(timestamps);
        if (timestamps.size() < period) {
            return emaMap;
        }

        BigDecimal sum = DecimalUtils.ZERO;
        for (int i = 0; i < period; i++) {
            sum = DecimalUtils.add(sum, numericValue(data.get(timestamps.get(i))));
        }
        BigDecimal previousEMA = DecimalUtils.divide(sum, period);
        emaMap.put(timestamps.get(period - 1), previousEMA);

        BigDecimal multiplier = DecimalUtils.divide(DecimalUtils.TWO, DecimalUtils.of(period + 1));
        for (int i = period; i < timestamps.size(); i++) {
            BigDecimal currentValue = numericValue(data.get(timestamps.get(i)));
            previousEMA = DecimalUtils.add(DecimalUtils.multiply(DecimalUtils.subtract(currentValue, previousEMA), multiplier),
                    previousEMA);
            emaMap.put(timestamps.get(i), previousEMA);
        }
        return emaMap;
    }

    private static BigDecimal numericValue(Object obj) {
        if (obj instanceof BigDecimal) {
            return (BigDecimal) obj;
        }
        if (obj instanceof Number) {
            return DecimalUtils.of((Number) obj);
        }
        if (obj instanceof Candle) {
            return ((Candle) obj).getClose();
        }
        throw new IllegalArgumentException("Unsupported data type");
    }
}
