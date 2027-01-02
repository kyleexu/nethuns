package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.commons.enums.PriceSource;

class PriceAndVolatilityIndicatorTest {

    @Test
    void priceIndicatorReadsSelectedField() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 12, 9, 11, 100},
                {11, 13, 10, 12, 200}
        });

        assertEquals(0, DecimalUtils.of(10).compareTo(new PriceIndicator(candles, PriceSource.OPEN)
                .getValue(IndicatorTestSupport.time(0))));
        assertEquals(0, DecimalUtils.of(13).compareTo(new PriceIndicator(candles, PriceSource.HIGH)
                .getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of(9).compareTo(new PriceIndicator(candles, PriceSource.LOW)
                .getValue(IndicatorTestSupport.time(0))));
        assertEquals(0, DecimalUtils.of(12).compareTo(new PriceIndicator(candles, PriceSource.CLOSE)
                .getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of(200).compareTo(new PriceIndicator(candles, PriceSource.VOLUME)
                .getValue(IndicatorTestSupport.time(1))));
    }

    @Test
    void bollingerBandsWidenWithMultiplier() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(1, 2, 3, 4, 5);
        BollingerBandsIndicator bands = new BollingerBandsIndicator(candles, 3, DecimalUtils.TWO);

        assertNull(bands.getMiddle().getValue(IndicatorTestSupport.time(1)));
        assertEquals(0, DecimalUtils.TWO.compareTo(bands.getMiddle().getValue(IndicatorTestSupport.time(2))));
        BigDecimal stdev = DecimalUtils.sqrt(DecimalUtils.divide(DecimalUtils.TWO, DecimalUtils.of(3)));
        assertEquals(0, DecimalUtils.add(DecimalUtils.TWO, DecimalUtils.multiply(DecimalUtils.TWO, stdev))
                .compareTo(bands.getUpper().getValue(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.subtract(DecimalUtils.TWO, DecimalUtils.multiply(DecimalUtils.TWO, stdev))
                .compareTo(bands.getLower().getValue(IndicatorTestSupport.time(2))));
    }

    @Test
    void atrUsesTrueRangeAndWilderSmoothing() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 12, 9, 11},
                {11, 14, 10, 13},
                {13, 13, 8, 9},
                {9, 11, 8, 10}
        });
        AtrIndicator atr = new AtrIndicator(candles, 2);

        // TR: 3, 4, 5, 3
        assertEquals(0, DecimalUtils.of("3.5").compareTo(atr.getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of("4.25").compareTo(atr.getValue(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.of("3.625").compareTo(atr.getValue(IndicatorTestSupport.time(3))));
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
        BigDecimal expectedHist = DecimalUtils.subtract(macd.getMacdLine().getValue(last), macd.getSignalLine().getValue(last));
        assertEquals(0, expectedHist.compareTo(macd.getHistogram().getValue(last)));
    }
}
