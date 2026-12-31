package com.gantenx.nethuns.engine.rule;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

class RisingEdgeRuleTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 86_400_000L;
    private static final long T3 = T2 + 86_400_000L;
    private static final long T4 = T3 + 86_400_000L;

    @Test
    void firesOnlyWhenConditionTurnsTrue() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, 60.0);
        rsi.put(T2, 75.0);
        rsi.put(T3, 80.0);
        rsi.put(T4, 65.0);

        RisingEdgeRule edge = new RisingEdgeRule(new OverIndicatorRule(rsi, 70.0), klines);
        assertFalse(edge.isSatisfied(T1));
        assertTrue(edge.isSatisfied(T2));
        assertFalse(edge.isSatisfied(T3));
        assertFalse(edge.isSatisfied(T4));
    }

    @Test
    void firstBarAlreadyTrueCountsAsEdge() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, 80.0);
        rsi.put(T2, 82.0);

        RisingEdgeRule edge = new RisingEdgeRule(new OverIndicatorRule(rsi, new ConstantIndicator<Double>(klines, 70.0)),
                klines);
        assertTrue(edge.isSatisfied(T1));
        assertFalse(edge.isSatisfied(T2));
    }

    private static Map<Long, Candle> klines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, new Candle(T1, 1, 1, 1, 1, 1));
        klines.put(T2, new Candle(T2, 1, 1, 1, 1, 1));
        klines.put(T3, new Candle(T3, 1, 1, 1, 1, 1));
        klines.put(T4, new Candle(T4, 1, 1, 1, 1, 1));
        return klines;
    }

    private static class IndicatorStub extends AbstractIndicator<Double> {
        IndicatorStub(Map<Long, Candle> klineMap) {
            super(klineMap);
            this.resultMap = new LinkedHashMap<Long, Double>();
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
