package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

class CrossIndicatorTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 86_400_000L;
    private static final long T3 = T2 + 86_400_000L;

    @Test
    void detectsCrossDownThroughThreshold() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, 40.0);
        rsi.put(T2, 35.0);
        rsi.put(T3, 25.0);

        CrossIndicator cross = new CrossIndicator(rsi, new ConstantIndicator<>(klines, 30.0));

        assertFalse(cross.getValue(T1));
        assertFalse(cross.getValue(T2));
        assertTrue(cross.getValue(T3));
    }

    @Test
    void firstBarBelowThresholdCountsAsCross() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, 20.0);
        rsi.put(T2, 18.0);
        rsi.put(T3, 22.0);

        CrossIndicator cross = new CrossIndicator(rsi, new ConstantIndicator<>(klines, 30.0));
        assertEquals(Boolean.TRUE, cross.getValue(T1));
        assertFalse(cross.getValue(T2));
    }

    private Map<Long, Candle> klines() {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, new Candle(T1, 1, 1, 1, 1, 1));
        klines.put(T2, new Candle(T2, 1, 1, 1, 1, 1));
        klines.put(T3, new Candle(T3, 1, 1, 1, 1, 1));
        return klines;
    }

    private static class IndicatorStub extends AbstractIndicator<Double> {
        IndicatorStub(Map<Long, Candle> klineMap) {
            super(klineMap);
            this.resultMap = new LinkedHashMap<>();
        }

        void put(long timestamp, double value) {
            resultMap.put(timestamp, value);
        }

        @Override
        protected Map<Long, Double> calculate() {
            return resultMap;
        }
    }
}
