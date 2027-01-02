package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class AdxCalculator {

    private AdxCalculator() {}

    public static Map<Long, AdxDetail> calculate(Map<Long, Candle> klineMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, AdxDetail> result = new TreeMap<Long, AdxDetail>();
        if (klineMap == null || klineMap.size() < period * 2) {
            return result;
        }
        List<Long> timestamps = CollectionUtils.getTimestamps(klineMap);
        int size = timestamps.size();
        BigDecimal[] tr = new BigDecimal[size];
        BigDecimal[] plusDm = new BigDecimal[size];
        BigDecimal[] minusDm = new BigDecimal[size];
        tr[0] = DecimalUtils.ZERO;
        plusDm[0] = DecimalUtils.ZERO;
        minusDm[0] = DecimalUtils.ZERO;
        for (int i = 1; i < size; i++) {
            Candle candle = klineMap.get(timestamps.get(i));
            Candle previous = klineMap.get(timestamps.get(i - 1));
            if (candle == null || previous == null || candle.getHigh() == null || candle.getLow() == null
                    || previous.getHigh() == null || previous.getLow() == null || previous.getClose() == null) {
                return result;
            }
            BigDecimal upMove = DecimalUtils.subtract(candle.getHigh(), previous.getHigh());
            BigDecimal downMove = DecimalUtils.subtract(previous.getLow(), candle.getLow());
            plusDm[i] = DecimalUtils.gt(upMove, downMove) && DecimalUtils.isPositive(upMove) ? upMove : DecimalUtils.ZERO;
            minusDm[i] = DecimalUtils.gt(downMove, upMove) && DecimalUtils.isPositive(downMove) ? downMove
                    : DecimalUtils.ZERO;
            tr[i] = AtrCalculator.trueRange(candle, previous.getClose());
        }

        BigDecimal smoothTr = sum(tr, 1, period);
        BigDecimal smoothPlus = sum(plusDm, 1, period);
        BigDecimal smoothMinus = sum(minusDm, 1, period);
        BigDecimal[] dx = new BigDecimal[size];
        BigDecimal[] plusDi = new BigDecimal[size];
        BigDecimal[] minusDi = new BigDecimal[size];
        for (int i = period; i < size; i++) {
            if (i > period) {
                smoothTr = wilder(smoothTr, tr[i], period);
                smoothPlus = wilder(smoothPlus, plusDm[i], period);
                smoothMinus = wilder(smoothMinus, minusDm[i], period);
            }
            plusDi[i] = directional(smoothPlus, smoothTr);
            minusDi[i] = directional(smoothMinus, smoothTr);
            dx[i] = dx(plusDi[i], minusDi[i]);
        }

        int firstAdx = period * 2 - 1;
        if (firstAdx >= size) {
            return result;
        }
        BigDecimal adxSum = DecimalUtils.ZERO;
        for (int i = period; i <= firstAdx; i++) {
            if (dx[i] == null) {
                return result;
            }
            adxSum = DecimalUtils.add(adxSum, dx[i]);
        }
        BigDecimal adx = DecimalUtils.divide(adxSum, period);
        put(result, timestamps.get(firstAdx), adx, plusDi[firstAdx], minusDi[firstAdx]);
        for (int i = firstAdx + 1; i < size; i++) {
            adx = DecimalUtils.divide(DecimalUtils.add(DecimalUtils.multiply(adx, DecimalUtils.of(period - 1)), dx[i]),
                    period);
            put(result, timestamps.get(i), adx, plusDi[i], minusDi[i]);
        }
        return result;
    }

    private static BigDecimal sum(BigDecimal[] values, int start, int count) {
        BigDecimal total = DecimalUtils.ZERO;
        for (int i = start; i < start + count; i++) {
            total = DecimalUtils.add(total, values[i]);
        }
        return total;
    }

    private static BigDecimal wilder(BigDecimal previous, BigDecimal current, int period) {
        return DecimalUtils.add(DecimalUtils.subtract(previous, DecimalUtils.divide(previous, period)), current);
    }

    private static BigDecimal directional(BigDecimal movement, BigDecimal range) {
        if (range == null || DecimalUtils.isZero(range)) {
            return DecimalUtils.ZERO;
        }
        return DecimalUtils.multiply(DecimalUtils.divide(movement, range), DecimalUtils.HUNDRED);
    }

    private static BigDecimal dx(BigDecimal plusDi, BigDecimal minusDi) {
        BigDecimal total = DecimalUtils.add(plusDi, minusDi);
        if (DecimalUtils.isZero(total)) {
            return DecimalUtils.ZERO;
        }
        return DecimalUtils.multiply(DecimalUtils.divide(DecimalUtils.abs(DecimalUtils.subtract(plusDi, minusDi)), total),
                DecimalUtils.HUNDRED);
    }

    private static void put(Map<Long, AdxDetail> result, Long timestamp, BigDecimal adx, BigDecimal plusDi,
            BigDecimal minusDi) {
        AdxDetail detail = new AdxDetail();
        detail.setAdx(adx);
        detail.setPlusDi(plusDi);
        detail.setMinusDi(minusDi);
        result.put(timestamp, detail);
    }
}
