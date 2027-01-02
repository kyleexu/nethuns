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
import com.gantenx.nethuns.engine.indicator.PriceIndicator;
import com.gantenx.nethuns.engine.indicator.SmaIndicator;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

class RuleTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 86_400_000L;
    private static final long T3 = T2 + 86_400_000L;
    private static final long T4 = T3 + 86_400_000L;

    @Test
    void booleanRulesCombineOperands() {
        Rule alwaysTrue = timestamp -> true;
        Rule alwaysFalse = timestamp -> false;

        assertTrue(alwaysTrue.and(alwaysTrue).isSatisfied(1L));
        assertFalse(alwaysTrue.and(alwaysFalse).isSatisfied(1L));
        assertTrue(alwaysTrue.or(alwaysFalse).isSatisfied(1L));
        assertTrue(alwaysFalse.negation().isSatisfied(1L));
    }

    @Test
    void compareAndDirectionRulesUseCurrentAndPreviousBar() {
        Map<Long, Candle> klines = klines(T1, T2, T3);
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(40));
        rsi.put(T2, DecimalUtils.of(30));
        rsi.put(T3, DecimalUtils.of(20));

        assertTrue(new OverIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T1));
        assertFalse(new OverIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T2));
        assertTrue(new OverOrEqualIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T2));
        assertTrue(new UnderIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T3));
        assertTrue(new UnderOrEqualIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T2));
        assertFalse(new OverIndicatorRule(rsi, DecimalUtils.of(30)).isSatisfied(T1 + 1));

        IndicatorStub direction = new IndicatorStub(klines);
        direction.put(T1, DecimalUtils.of(20));
        direction.put(T2, DecimalUtils.of(25));
        direction.put(T3, DecimalUtils.of(22));
        assertFalse(new IsRisingRule(direction).isSatisfied(T1));
        assertTrue(new IsRisingRule(direction).isSatisfied(T2));
        assertTrue(new IsFallingRule(direction).isSatisfied(T3));
    }

    @Test
    void risingEdgeFiresOnlyWhenConditionTurnsTrue() {
        Map<Long, Candle> klines = klines(T1, T2, T3, T4);
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(60));
        rsi.put(T2, DecimalUtils.of(75));
        rsi.put(T3, DecimalUtils.of(80));
        rsi.put(T4, DecimalUtils.of(65));

        RisingEdgeRule edge = new RisingEdgeRule(new OverIndicatorRule(rsi, DecimalUtils.of(70)), klines);
        assertFalse(edge.isSatisfied(T1));
        assertTrue(edge.isSatisfied(T2));
        assertFalse(edge.isSatisfied(T3));

        IndicatorStub first = new IndicatorStub(klines);
        first.put(T1, DecimalUtils.of(80));
        first.put(T2, DecimalUtils.of(82));
        RisingEdgeRule firstEdge = new RisingEdgeRule(
                new OverIndicatorRule(first, new ConstantIndicator<BigDecimal>(klines, DecimalUtils.of(70))), klines);
        assertTrue(firstEdge.isSatisfied(T1));
        assertFalse(firstEdge.isSatisfied(T2));
    }

    @Test
    void smaCrossAndFilterCanBeCombined() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long[] closes = {10, 9, 8, 9, 12, 14, 13, 10};
        long timestamp = T1;
        for (long close : closes) {
            klines.put(timestamp, new Candle(timestamp, close, close, close, close, 1));
            timestamp += 86_400_000L;
        }

        PriceIndicator close = new PriceIndicator(klines);
        SmaIndicator fast = new SmaIndicator(close, 2);
        SmaIndicator slow = new SmaIndicator(close, 3);
        Rule entry = new CrossedUpIndicatorRule(fast, slow).and(new OverIndicatorRule(close, DecimalUtils.of(11)));
        Rule exit = new CrossedDownIndicatorRule(fast, slow)
                .or(new UnderIndicatorRule(close, new ConstantIndicator<BigDecimal>(klines, DecimalUtils.of(12))));

        assertTrue(entry.isSatisfied(T1 + 4 * 86_400_000L));
        assertTrue(exit.isSatisfied(T1 + 7 * 86_400_000L));
    }

    private static Map<Long, Candle> klines(long... timestamps) {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        for (long timestamp : timestamps) {
            klines.put(timestamp, new Candle(timestamp, 1, 1, 1, 1, 1));
        }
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
