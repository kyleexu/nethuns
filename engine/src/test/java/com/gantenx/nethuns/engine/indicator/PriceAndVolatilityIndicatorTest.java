package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;

class PriceAndVolatilityIndicatorTest {

    @Test
    void priceIndicatorReadsSelectedField() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new double[][] {
                {10, 12, 9, 11, 100},
                {11, 13, 10, 12, 200}
        });

        assertEquals(10.0, new PriceIndicator(candles, PriceSource.OPEN).getValue(IndicatorTestSupport.time(0)), 1e-9);
        assertEquals(13.0, new PriceIndicator(candles, PriceSource.HIGH).getValue(IndicatorTestSupport.time(1)), 1e-9);
        assertEquals(9.0, new PriceIndicator(candles, PriceSource.LOW).getValue(IndicatorTestSupport.time(0)), 1e-9);
        assertEquals(12.0, new PriceIndicator(candles, PriceSource.CLOSE).getValue(IndicatorTestSupport.time(1)), 1e-9);
        assertEquals(200.0, new PriceIndicator(candles, PriceSource.VOLUME).getValue(IndicatorTestSupport.time(1)), 1e-9);
    }

    @Test
    void bollingerBandsWidenWithMultiplier() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4, 5);
        BollingerBandsIndicator bands = new BollingerBandsIndicator(candles, 3, 2.0);

        assertNull(bands.getMiddle().getValue(IndicatorTestSupport.time(1)));
        assertEquals(2.0, bands.getMiddle().getValue(IndicatorTestSupport.time(2)), 1e-9);
        double stdev = Math.sqrt(2.0 / 3.0);
        assertEquals(2.0 + 2.0 * stdev, bands.getUpper().getValue(IndicatorTestSupport.time(2)), 1e-9);
        assertEquals(2.0 - 2.0 * stdev, bands.getLower().getValue(IndicatorTestSupport.time(2)), 1e-9);
    }

    @Test
    void atrUsesTrueRangeAndWilderSmoothing() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new double[][] {
                {10, 12, 9, 11},
                {11, 14, 10, 13},
                {13, 13, 8, 9},
                {9, 11, 8, 10}
        });
        AtrIndicator atr = new AtrIndicator(candles, 2);

        // TR: 3, 4, 5, 3
        assertEquals(3.5, atr.getValue(IndicatorTestSupport.time(1)), 1e-9);
        assertEquals(4.25, atr.getValue(IndicatorTestSupport.time(2)), 1e-9);
        assertEquals(3.625, atr.getValue(IndicatorTestSupport.time(3)), 1e-9);
    }

    @Test
    void macdIndicatorExposesThreeLines() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(
                1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
                11, 12, 13, 14, 15, 16, 17, 18, 19, 20,
                21, 22, 23, 24, 25, 26, 27, 28, 29, 30,
                31, 32, 33, 34, 35);
        MacdIndicator macd = new MacdIndicator(candles, 3, 6, 3);

        Long last = IndicatorTestSupport.time(34);
        assertTrue(macd.getMacdLine().getValue(last) != null);
        assertTrue(macd.getSignalLine().getValue(last) != null);
        double expectedHist = macd.getMacdLine().getValue(last) - macd.getSignalLine().getValue(last);
        assertEquals(expectedHist, macd.getHistogram().getValue(last), 1e-9);
    }
}
