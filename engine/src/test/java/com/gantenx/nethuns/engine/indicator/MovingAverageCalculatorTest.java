package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;

class MovingAverageCalculatorTest {

    @Test
    void smaUsesTrailingWindow() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4, 5);
        Map<Long, Double> sma = SmaCalculator.calculate(candles, 3);

        assertFalse(sma.containsKey(IndicatorTestSupport.time(0)));
        assertFalse(sma.containsKey(IndicatorTestSupport.time(1)));
        assertEquals(2.0, sma.get(IndicatorTestSupport.time(2)), 1e-9);
        assertEquals(3.0, sma.get(IndicatorTestSupport.time(3)), 1e-9);
        assertEquals(4.0, sma.get(IndicatorTestSupport.time(4)), 1e-9);
    }

    @Test
    void emaSeedsWithSmaThenSmooths() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4);
        Map<Long, Double> ema = EmaCalculator.calculate(candles, 3);

        assertEquals(2.0, ema.get(IndicatorTestSupport.time(2)), 1e-9);
        assertEquals(3.0, ema.get(IndicatorTestSupport.time(3)), 1e-9);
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
        assertEquals(1.5, sma.getValue(IndicatorTestSupport.time(1)), 1e-9);
        assertEquals(3.5, sma.getValue(IndicatorTestSupport.time(3)), 1e-9);
        assertTrue(sma.getValue(IndicatorTestSupport.time(0)) == null);
    }
}
