package com.gantenx.nethuns.engine.indicator;


import static com.gantenx.nethuns.commons.constant.Constants.RSI_PERIOD;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import lombok.extern.slf4j.Slf4j;


@Slf4j
public class RsiCalculator {

    public static Map<Long, BigDecimal> calculateRSI(Map<Long, Candle> candleMap) {
        return calculateRSI(candleMap, RSI_PERIOD);
    }

    public static Map<Long, BigDecimal> calculateRSI(Map<Long, Candle> candleMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, BigDecimal> rsiMap = new TreeMap<>();
        List<Long> timestamps = CollectionUtils.getTimestamps(candleMap);

        if (timestamps.size() < period + 1) {
            // 返回空Map如果数据不足
            return rsiMap;
        }

        // 第一步：计算价格变化
        List<BigDecimal> changes = new ArrayList<>();
        for (int i = 1; i < timestamps.size(); i++) {
            BigDecimal currentClose = candleMap.get(timestamps.get(i)).getClose();
            BigDecimal previousClose = candleMap.get(timestamps.get(i - 1)).getClose();
            changes.add(DecimalUtils.subtract(currentClose, previousClose));
        }

        // 第二步：计算初始平均涨跌
        BigDecimal avgGain = DecimalUtils.ZERO;
        BigDecimal avgLoss = DecimalUtils.ZERO;

        // 计算第一个RSI值的平均涨跌
        for (int i = 0; i < period; i++) {
            BigDecimal change = changes.get(i);
            if (DecimalUtils.isPositive(change)) {
                avgGain = DecimalUtils.add(avgGain, change);
            } else {
                avgLoss = DecimalUtils.add(avgLoss, DecimalUtils.negate(change));
            }
        }

        avgGain = DecimalUtils.divide(avgGain, period);
        avgLoss = DecimalUtils.divide(avgLoss, period);

        // 第三步：使用Wilder's smoothing计算后续的RSI值
        // 添加第一个RSI值
        BigDecimal rsi = toRsi(avgGain, avgLoss);
        rsiMap.put(timestamps.get(period), rsi);

        // 计算剩余的RSI值
        for (int i = period; i < changes.size(); i++) {
            BigDecimal change = changes.get(i);
            BigDecimal gain = DecimalUtils.max(DecimalUtils.ZERO, change);
            BigDecimal loss = DecimalUtils.max(DecimalUtils.ZERO, DecimalUtils.negate(change));

            // Wilder's smoothing
            avgGain = DecimalUtils.divide(DecimalUtils.add(DecimalUtils.multiply(avgGain, DecimalUtils.of(period - 1)), gain), period);
            avgLoss = DecimalUtils.divide(DecimalUtils.add(DecimalUtils.multiply(avgLoss, DecimalUtils.of(period - 1)), loss), period);

            rsi = toRsi(avgGain, avgLoss);
            rsiMap.put(timestamps.get(i + 1), rsi);
        }

        return rsiMap;
    }

    private static BigDecimal toRsi(BigDecimal avgGain, BigDecimal avgLoss) {
        if (DecimalUtils.isZero(avgLoss)) {
            return DecimalUtils.isZero(avgGain) ? DecimalUtils.FIFTY : DecimalUtils.HUNDRED;
        }
        BigDecimal rs = DecimalUtils.divide(avgGain, avgLoss);
        BigDecimal rsi = DecimalUtils.subtract(DecimalUtils.HUNDRED, DecimalUtils.divide(DecimalUtils.HUNDRED, DecimalUtils.add(DecimalUtils.ONE, rs)));
        return DecimalUtils.min(DecimalUtils.HUNDRED, DecimalUtils.max(DecimalUtils.ZERO, rsi));
    }
}
