package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

class MovingAverageCalculatorTest {

    @Test
    void smaUsesTrailingWindow() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4, 5);
        Map<Long, BigDecimal> sma = SmaCalculator.calculate(candles, 3);

        assertFalse(sma.containsKey(IndicatorTestSupport.time(0)));
        assertFalse(sma.containsKey(IndicatorTestSupport.time(1)));
        assertEquals(0, DecimalUtils.TWO.compareTo(sma.get(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.of(3).compareTo(sma.get(IndicatorTestSupport.time(3))));
        assertEquals(0, DecimalUtils.of(4).compareTo(sma.get(IndicatorTestSupport.time(4))));
    }

    @Test
    void emaSeedsWithSmaThenSmooths() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4);
        Map<Long, BigDecimal> ema = EmaCalculator.calculate(candles, 3);

        assertEquals(0, DecimalUtils.TWO.compareTo(ema.get(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.of(3).compareTo(ema.get(IndicatorTestSupport.time(3))));
    }

    @Test
    void emaKeepsBoundedScaleOverLongSeries() {
        long[] closes = new long[240];
        for (int i = 0; i < closes.length; i++) {
            closes[i] = 100 + (i % 17);
        }
        Map<Long, BigDecimal> ema = EmaCalculator.calculate(IndicatorTestSupport.closes(closes), 12);
        BigDecimal last = ema.get(IndicatorTestSupport.time(closes.length - 1));
        assertTrue(last.scale() <= DecimalUtils.SCALE);
        assertTrue(last.toPlainString().length() < 40);
    }

    @Test
    void rejectsNonPositivePeriod() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3);
        assertThrows(IllegalArgumentException.class, () -> SmaCalculator.calculate(candles, 0));
        assertThrows(IllegalArgumentException.class, () -> EmaCalculator.calculate(candles, 0));
    }

    @Test
    void smaIndicatorReadsCloseByDefault() {
        SmaIndicator sma = new SmaIndicator(IndicatorTestSupport.closes(1, 2, 3, 4), 2);
        assertEquals(0, DecimalUtils.of("1.5").compareTo(sma.getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of("3.5").compareTo(sma.getValue(IndicatorTestSupport.time(3))));
        assertTrue(sma.getValue(IndicatorTestSupport.time(0)) == null);
    }
}
