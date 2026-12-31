package com.gantenx.nethuns.engine.indicator;


import static com.gantenx.nethuns.commons.constant.Constants.RSI_PERIOD;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import lombok.extern.slf4j.Slf4j;


@Slf4j
public class RsiCalculator {

    public static Map<Long, Double> calculateRSI(Map<Long, Candle> candleMap) {
        return calculateRSI(candleMap, RSI_PERIOD);
    }

    public static Map<Long, Double> calculateRSI(Map<Long, Candle> candleMap, int period) {
        IndicatorSupport.requirePeriod(period);
        Map<Long, Double> rsiMap = new TreeMap<>();
        List<Long> timestamps = CollectionUtils.getTimestamps(candleMap);

        if (timestamps.size() < period + 1) {
            // 返回空Map如果数据不足
            return rsiMap;
        }

        // 第一步：计算价格变化
        List<Double> changes = new ArrayList<>();
        for (int i = 1; i < timestamps.size(); i++) {
            double currentClose = candleMap.get(timestamps.get(i)).getClose();
            double previousClose = candleMap.get(timestamps.get(i - 1)).getClose();
            changes.add(currentClose - previousClose);
        }

        // 第二步：计算初始平均涨跌
        double avgGain = 0;
        double avgLoss = 0;

        // 计算第一个RSI值的平均涨跌
        for (int i = 0; i < period; i++) {
            double change = changes.get(i);
            if (change > 0) {
                avgGain += change;
            } else {
                avgLoss += -change;
            }
        }

        avgGain = avgGain / period;
        avgLoss = avgLoss / period;

        // 第三步：使用Wilder's smoothing计算后续的RSI值
        // 添加第一个RSI值
        double rsi = toRsi(avgGain, avgLoss);
        rsiMap.put(timestamps.get(period), rsi);

        // 计算剩余的RSI值
        for (int i = period; i < changes.size(); i++) {
            double change = changes.get(i);
            double gain = Math.max(0, change);
            double loss = Math.max(0, -change);

            // Wilder's smoothing
            avgGain = ((avgGain * (period - 1)) + gain) / period;
            avgLoss = ((avgLoss * (period - 1)) + loss) / period;

            rsi = toRsi(avgGain, avgLoss);
            rsiMap.put(timestamps.get(i + 1), rsi);
        }

        return rsiMap;
    }

    private static double toRsi(double avgGain, double avgLoss) {
        if (avgLoss == 0) {
            return avgGain == 0 ? 50.0 : 100.0;
        }
        double rs = avgGain / avgLoss;
        double rsi = 100 - (100 / (1 + rs));
        return Math.min(100, Math.max(0, rsi));
    }
}
