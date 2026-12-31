package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

class CrossIndicatorTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 86_400_000L;
    private static final long T3 = T2 + 86_400_000L;

    @Test
    void detectsCrossDownThroughThreshold() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(40));
        rsi.put(T2, DecimalUtils.of(35));
        rsi.put(T3, DecimalUtils.of(25));

        CrossIndicator cross = new CrossIndicator(rsi, new ConstantIndicator<>(klines, DecimalUtils.of(30)));

        assertFalse(cross.getValue(T1));
        assertFalse(cross.getValue(T2));
        assertTrue(cross.getValue(T3));
    }

    @Test
    void firstBarBelowThresholdCountsAsCross() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(20));
        rsi.put(T2, DecimalUtils.of(18));
        rsi.put(T3, DecimalUtils.of(22));

        CrossIndicator cross = new CrossIndicator(rsi, new ConstantIndicator<>(klines, DecimalUtils.of(30)));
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

    private static class IndicatorStub extends AbstractIndicator<BigDecimal> {
        IndicatorStub(Map<Long, Candle> klineMap) {
            super(klineMap);
            this.resultMap = new LinkedHashMap<>();
        }

        void put(long timestamp, BigDecimal value) {
            resultMap.put(timestamp, value);
        }

        @Override
        protected Map<Long, BigDecimal> calculate() {
            return resultMap;
        }
    }
}
