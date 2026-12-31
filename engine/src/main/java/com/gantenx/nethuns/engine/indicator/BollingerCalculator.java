package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.Decimal;

public final class BollingerCalculator {

    private BollingerCalculator() {}

    public static Map<Long, BollingerDetail> calculate(Map<Long, Candle> klineMap, int period, BigDecimal multiplier) {
        return calculate(IndicatorSupport.closeSeries(klineMap), CollectionUtils.getTimestamps(klineMap), period,
                multiplier);
    }

    static Map<Long, BollingerDetail> calculate(Map<Long, BigDecimal> series, List<Long> timestamps, int period,
            BigDecimal multiplier) {
        IndicatorSupport.requirePeriod(period);
        if (multiplier == null || Decimal.le(multiplier, Decimal.ZERO)) {
            throw new IllegalArgumentException("multiplier must be > 0");
        }
        Map<Long, BollingerDetail> result = new TreeMap<Long, BollingerDetail>();
        Map<Long, BigDecimal> middle = SmaCalculator.calculate(series, timestamps, period);
        if (series == null || timestamps == null) {
            return result;
        }

        for (int i = period - 1; i < timestamps.size(); i++) {
            Long timestamp = timestamps.get(i);
            BigDecimal sma = middle.get(timestamp);
            if (sma == null) {
                continue;
            }
            BigDecimal variance = Decimal.ZERO;
            boolean complete = true;
            for (int j = i - period + 1; j <= i; j++) {
                BigDecimal value = series.get(timestamps.get(j));
                if (value == null) {
                    complete = false;
                    break;
                }
                BigDecimal delta = Decimal.subtract(value, sma);
                variance = Decimal.add(variance, Decimal.multiply(delta, delta));
            }
            if (!complete) {
                continue;
            }
            BigDecimal stdev = Decimal.sqrt(Decimal.divide(variance, period));
            BollingerDetail detail = new BollingerDetail();
            detail.setMiddle(sma);
            detail.setUpper(Decimal.add(sma, Decimal.multiply(multiplier, stdev)));
            detail.setLower(Decimal.subtract(sma, Decimal.multiply(multiplier, stdev)));
            result.put(timestamp, detail);
        }
        return result;
    }
}
