package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class KdjCalculator {

    private static final BigDecimal THREE = DecimalUtils.of(3);

    private KdjCalculator() {}

    public static Map<Long, KdjDetail> calculate(Map<Long, Candle> klineMap, int period, int kPeriod, int dPeriod) {
        IndicatorSupport.requirePeriod(period);
        IndicatorSupport.requirePeriod(kPeriod);
        IndicatorSupport.requirePeriod(dPeriod);
        Map<Long, KdjDetail> result = new TreeMap<Long, KdjDetail>();
        if (klineMap == null || klineMap.size() < period) {
            return result;
        }
        Map<Long, DonchianDetail> range = DonchianCalculator.calculate(klineMap, period);
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        BigDecimal k = null;
        BigDecimal d = null;
        for (Long timestamp : timestamps) {
            DonchianDetail detail = range.get(timestamp);
            Candle candle = klineMap.get(timestamp);
            if (detail == null || candle == null || candle.getClose() == null) {
                continue;
            }
            BigDecimal rsv = rsv(candle.getClose(), detail.getHigh(), detail.getLow());
            k = k == null ? rsv : smooth(k, rsv, kPeriod);
            d = d == null ? k : smooth(d, k, dPeriod);
            KdjDetail row = new KdjDetail();
            row.setK(k);
            row.setD(d);
            row.setJ(DecimalUtils.subtract(DecimalUtils.multiply(THREE, k), DecimalUtils.multiply(DecimalUtils.TWO, d)));
            result.put(timestamp, row);
        }
        return result;
    }

    private static BigDecimal rsv(BigDecimal close, BigDecimal high, BigDecimal low) {
        BigDecimal span = DecimalUtils.subtract(high, low);
        if (DecimalUtils.isZero(span)) {
            return DecimalUtils.FIFTY;
        }
        return DecimalUtils.multiply(DecimalUtils.divide(DecimalUtils.subtract(close, low), span), DecimalUtils.HUNDRED);
    }

    private static BigDecimal smooth(BigDecimal previous, BigDecimal current, int period) {
        BigDecimal weighted = DecimalUtils.add(DecimalUtils.multiply(previous, DecimalUtils.of(period - 1)), current);
        return DecimalUtils.divide(weighted, period);
    }
}
