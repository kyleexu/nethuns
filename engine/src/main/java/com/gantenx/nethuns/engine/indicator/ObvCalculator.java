package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class ObvCalculator {

    private ObvCalculator() {}

    public static Map<Long, BigDecimal> calculate(Map<Long, Candle> klineMap) {
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (klineMap == null || klineMap.isEmpty()) {
            return result;
        }
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        BigDecimal obv = null;
        BigDecimal previousClose = null;
        for (Long timestamp : timestamps) {
            Candle candle = klineMap.get(timestamp);
            if (candle == null || candle.getClose() == null || candle.getVolume() == null) {
                continue;
            }
            if (obv == null) {
                obv = candle.getVolume();
            } else if (DecimalUtils.gt(candle.getClose(), previousClose)) {
                obv = DecimalUtils.add(obv, candle.getVolume());
            } else if (DecimalUtils.lt(candle.getClose(), previousClose)) {
                obv = DecimalUtils.subtract(obv, candle.getVolume());
            }
            previousClose = candle.getClose();
            result.put(timestamp, obv);
        }
        return result;
    }
}
