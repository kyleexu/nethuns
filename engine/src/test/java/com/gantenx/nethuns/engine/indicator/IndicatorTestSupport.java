package com.gantenx.nethuns.engine.indicator;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;

final class IndicatorTestSupport {

    static final long DAY = 86_400_000L;
    static final long T0 = 1_704_067_200_000L;

    private IndicatorTestSupport() {}

    static Map<Long, Candle> closes(double... closes) {
        Map<Long, Candle> candles = new LinkedHashMap<Long, Candle>();
        long timestamp = T0;
        for (double close : closes) {
            candles.put(timestamp, new Candle(timestamp, close, close, close, close, 1.0));
            timestamp += DAY;
        }
        return candles;
    }

    static Map<Long, Candle> ohlc(double[][] bars) {
        Map<Long, Candle> candles = new LinkedHashMap<Long, Candle>();
        long timestamp = T0;
        for (double[] bar : bars) {
            candles.put(timestamp, new Candle(timestamp, bar[0], bar[1], bar[2], bar[3], bar.length > 4 ? bar[4] : 1.0));
            timestamp += DAY;
        }
        return candles;
    }

    static long time(int index) {
        return T0 + index * DAY;
    }
}
