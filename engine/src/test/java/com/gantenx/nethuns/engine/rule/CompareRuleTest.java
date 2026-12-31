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

class CompareRuleTest {

    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 86_400_000L;
    private static final long T3 = T2 + 86_400_000L;

    @Test
    void compareRulesRespectThresholdAndMissingValues() {
        Map<Long, Candle> klines = klines();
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
    }

    @Test
    void risingAndFallingUsePreviousBar() {
        Map<Long, Candle> klines = klines();
        IndicatorStub rsi = new IndicatorStub(klines);
        rsi.put(T1, DecimalUtils.of(20));
        rsi.put(T2, DecimalUtils.of(25));
        rsi.put(T3, DecimalUtils.of(22));

        IsRisingRule rising = new IsRisingRule(rsi);
        IsFallingRule falling = new IsFallingRule(rsi);
        assertFalse(rising.isSatisfied(T1));
        assertTrue(rising.isSatisfied(T2));
        assertFalse(rising.isSatisfied(T3));
        assertTrue(falling.isSatisfied(T3));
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

        long crossUp = T1 + 4 * 86_400_000L;
        long laterDrop = T1 + 7 * 86_400_000L;
        assertTrue(entry.isSatisfied(crossUp));
        assertTrue(exit.isSatisfied(laterDrop));
    }

    private Map<Long, Candle> klines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, new Candle(T1, 1, 1, 1, 1, 1));
        klines.put(T2, new Candle(T2, 1, 1, 1, 1, 1));
        klines.put(T3, new Candle(T3, 1, 1, 1, 1, 1));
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
