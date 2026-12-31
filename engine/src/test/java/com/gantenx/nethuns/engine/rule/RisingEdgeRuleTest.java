package com.gantenx.nethuns.engine.rule;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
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
        rsi.put(T1, DecimalUtils.of(60));
        rsi.put(T2, DecimalUtils.of(75));
        rsi.put(T3, DecimalUtils.of(80));
        rsi.put(T4, DecimalUtils.of(65));

        RisingEdgeRule edge = new RisingEdgeRule(new OverIndicatorRule(rsi, DecimalUtils.of(70)), klines);
        assertFalse(edge.isSatisfied(T1));
        assertTrue(edge.isSatisfied(T2));
        assertFalse(edge.isSatisfied(T3));
        assertFalse(edge.isSatisfied(T4));
    }

    @Test
    void firstBarAlreadyTrueCountsAsEdge() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(80));
        rsi.put(T2, DecimalUtils.of(82));

        RisingEdgeRule edge = new RisingEdgeRule(
                new OverIndicatorRule(rsi, new ConstantIndicator<BigDecimal>(klines, DecimalUtils.of(70))), klines);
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

    private static class IndicatorStub extends AbstractIndicator<BigDecimal> {
        IndicatorStub(Map<Long, Candle> klineMap) {
            super(klineMap);
            this.resultMap = new LinkedHashMap<Long, BigDecimal>();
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
