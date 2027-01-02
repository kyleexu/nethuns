package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class RocCalculator {

    private RocCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (klineMap == null || klineMap.size() <= period) {
            return result;
        }
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        for (int i = period; i < timestamps.size(); i++) {
            Candle current = klineMap.get(timestamps.get(i));
            Candle previous = klineMap.get(timestamps.get(i - period));
            if (current == null || previous == null || current.getClose() == null || previous.getClose() == null
                    || DecimalUtils.isZero(previous.getClose())) {
                continue;
            }
            BigDecimal change = DecimalUtils.divide(current.getClose(), previous.getClose());
            result.put(timestamps.get(i),
                    DecimalUtils.multiply(DecimalUtils.subtract(change, DecimalUtils.ONE), DecimalUtils.HUNDRED));
        }
        return result;
    }
}
