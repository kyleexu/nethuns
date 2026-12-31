package com.gantenx.nethuns.engine.indicator;

import static com.gantenx.nethuns.commons.enums.Index.DIF;
import static com.gantenx.nethuns.commons.enums.Index.EMA;
import java.awt.Color;
import java.math.BigDecimal;
import java.util.*;
import com.gantenx.nethuns.commons.enums.Index;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.MacdDetail;


public class MacdCalculator {

    public static Map<Long, MacdDetail> calculateMACDWithDetails(Map<Long, Candle> candleMap) {
        return calculateMACDWithDetails(candleMap, 12, 26, 9);
    }

    public static Map<Long, MacdDetail> calculateMACDWithDetails(Map<Long, Candle> candleMap, int fastLength,
            int slowLength, int signalLength) {
        IndicatorSupport.requirePeriod(fastLength);
        IndicatorSupport.requirePeriod(slowLength);
        IndicatorSupport.requirePeriod(signalLength);
        // Index 包括 DIF 和 EMA
        Map<Index, Map<Long, BigDecimal>> indexMapMap = calculateMACD(candleMap, fastLength, slowLength, signalLength);

        // 构建 MACD 主线（DIF）
        Map<Long, MacdDetail> resultMap = new HashMap<>();
        Map<Long, BigDecimal> difMap = indexMapMap.get(DIF);
        Map<Long, BigDecimal> emaMap = indexMapMap.get(EMA);

        // 设置 MACD 主线和信号线
        for (Long timestamp : difMap.keySet()) {
            BigDecimal dif = difMap.get(timestamp);
            BigDecimal ema = emaMap.get(timestamp);

            if (Objects.isNull(dif) || Objects.isNull(ema)) {
                continue;
            }
            MacdDetail macdDetail = new MacdDetail();
            macdDetail.setMacdLine(dif);
            macdDetail.setSignalLine(ema);
            macdDetail.setHistogram(DecimalUtils.subtract(dif, ema));
            resultMap.put(timestamp, macdDetail);
        }

        // 交叉点与直方图颜色计算
        List<Long> sortedTimestamps = CollectionUtils.getTimestamps(resultMap);
        Long previousTimestamp = null;

        for (Long timestamp : sortedTimestamps) {
            MacdDetail macdDetail = resultMap.get(timestamp);
            // 颜色逻辑
            Color color = determineHistogramColor(previousTimestamp, macdDetail, resultMap);
            macdDetail.setHistogramColor(color);
            previousTimestamp = timestamp;
        }

        return resultMap;
    }

    private static Color determineHistogramColor(Long previousTimestamp, MacdDetail macdDetail,
            Map<Long, MacdDetail> resultMap) {
        if (previousTimestamp == null) {
            return Color.GRAY; // 没有前一个时间点，返回默认颜色
        } else {
            BigDecimal previousHistogram = resultMap.get(previousTimestamp).getHistogram();
            BigDecimal currentHistogram = macdDetail.getHistogram();

            if (DecimalUtils.isPositive(currentHistogram)) {
                // 直方图值大于 0
                return DecimalUtils.gt(currentHistogram, previousHistogram) ? Color.RED : Color.PINK;
            } else {
                // 直方图值小于 0
                return DecimalUtils.gt(currentHistogram, previousHistogram) ? Color.GREEN.brighter() : Color.GREEN.darker();
            }
        }
    }

    private static Map<Index, Map<Long, BigDecimal>> calculateMACD(Map<Long, Candle> candleMap, int fastLength,
            int slowLength, int signalLength) {
        Map<Long, BigDecimal> shortEMA = calculateEMA(candleMap, fastLength); // 12日EMA
        Map<Long, BigDecimal> longEMA = calculateEMA(candleMap, slowLength); // 26日EMA

        // 计算MACD线（DIF）
        Map<Long, BigDecimal> macdLine = new HashMap<>();
        for (Long timestamp : candleMap.keySet()) {
            if (shortEMA.containsKey(timestamp) && longEMA.containsKey(timestamp)) {
                BigDecimal shortValue = shortEMA.get(timestamp);
                BigDecimal longValue = longEMA.get(timestamp);
                macdLine.put(timestamp, DecimalUtils.subtract(shortValue, longValue));
            }
        }

        // 计算信号线（DEA）- 9日EMA
        Map<Long, BigDecimal> signalLine = calculateEMA(macdLine, signalLength);

        Map<Index, Map<Long, BigDecimal>> result = new HashMap<>();
        result.put(DIF, macdLine);
        result.put(EMA, signalLine);

        return result;
    }

    public static Map<Long, BigDecimal> calculateEMA(Map<Long, ?> data, int period) {
        return EmaCalculator.calculate(data, period);
    }

}
