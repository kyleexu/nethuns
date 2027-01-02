package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class DonchianCalculator {

    private DonchianCalculator() {}

    public static Map<Long, DonchianDetail> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, DonchianDetail> result = new TreeMap<Long, DonchianDetail>();
        if (klineMap == null || klineMap.size() < period) {
            return result;
        }
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        for (int i = period - 1; i < timestamps.size(); i++) {
            BigDecimal high = null;
            BigDecimal low = null;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                Candle candle = klineMap.get(timestamps.get(j));
                if (candle == null || candle.getHigh() == null || candle.getLow() == null) {
                    complete = false;
                    break;
                }
                high = high == null ? candle.getHigh() : DecimalUtils.max(high, candle.getHigh());
                low = low == null ? candle.getLow() : DecimalUtils.min(low, candle.getLow());
            }
            if (!complete) {
                continue;
            }
            DonchianDetail detail = new DonchianDetail();
            detail.setHigh(high);
            detail.setLow(low);
            result.put(timestamps.get(i), detail);
        }
        return result;
    }
}
