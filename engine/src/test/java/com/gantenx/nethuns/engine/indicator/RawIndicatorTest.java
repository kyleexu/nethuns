package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

class RawIndicatorTest {

    @Test
    void donchianTracksWindowHighAndLow() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 12, 9, 11},
                {11, 15, 10, 14},
                {14, 14, 8, 9},
                {9, 11, 7, 10}
        });
        DonchianIndicator donchian = new DonchianIndicator(candles, 3);

        assertNull(donchian.getHigh().getValue(IndicatorTestSupport.time(1)));
        assertEquals(0, DecimalUtils.of(15).compareTo(donchian.getHigh().getValue(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.of(8).compareTo(donchian.getLow().getValue(IndicatorTestSupport.time(2))));
        assertEquals(0, DecimalUtils.of(15).compareTo(donchian.getHigh().getValue(IndicatorTestSupport.time(3))));
        assertEquals(0, DecimalUtils.of(7).compareTo(donchian.getLow().getValue(IndicatorTestSupport.time(3))));
    }

    @Test
    void kdjKeepsJOnTheSameScaleAsKAndD() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 12, 9, 11},
                {11, 13, 10, 12},
                {12, 14, 11, 13},
                {13, 13, 8, 9},
                {9, 11, 8, 10}
        });
        KdjIndicator kdj = new KdjIndicator(candles, 3, 3, 3);
        Long last = IndicatorTestSupport.time(4);
        BigDecimal k = kdj.getK().getValue(last);
        BigDecimal d = kdj.getD().getValue(last);
        BigDecimal j = kdj.getJ().getValue(last);

        assertTrue(k != null && d != null && j != null);
        BigDecimal expected = DecimalUtils.subtract(DecimalUtils.multiply(DecimalUtils.of(3), k),
                DecimalUtils.multiply(DecimalUtils.TWO, d));
        assertEquals(0, expected.compareTo(j));
    }

    @Test
    void rocIsPercentChangeOverThePeriod() {
        Map<Long, Candle> candles = IndicatorTestSupport.closes(100, 110, 121);
        RocIndicator roc = new RocIndicator(candles, 1);

        assertNull(roc.getValue(IndicatorTestSupport.time(0)));
        assertEquals(0, DecimalUtils.of(10).compareTo(roc.getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of(10).compareTo(roc.getValue(IndicatorTestSupport.time(2))));
    }

    @Test
    void cciIsZeroWhenTypicalPriceDoesNotMove() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 10, 10, 10},
                {10, 10, 10, 10},
                {10, 10, 10, 10}
        });
        CciIndicator cci = new CciIndicator(candles, 3);

        assertEquals(0, DecimalUtils.ZERO.compareTo(cci.getValue(IndicatorTestSupport.time(2))));
    }

    @Test
    void obvAddsVolumeOnUpClosesAndSubtractsOnDownCloses() {
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(new long[][] {
                {10, 10, 10, 10, 100},
                {10, 12, 10, 12, 40},
                {12, 12, 9, 9, 15}
        });
        ObvIndicator obv = new ObvIndicator(candles);

        assertEquals(0, DecimalUtils.of(100).compareTo(obv.getValue(IndicatorTestSupport.time(0))));
        assertEquals(0, DecimalUtils.of(140).compareTo(obv.getValue(IndicatorTestSupport.time(1))));
        assertEquals(0, DecimalUtils.of(125).compareTo(obv.getValue(IndicatorTestSupport.time(2))));
    }

    @Test
    void adxExposesStrengthAndBothDirections() {
        long[][] bars = new long[40][];
        for (int i = 0; i < bars.length; i++) {
            long close = 10 + i;
            bars[i] = new long[] {close, close + 1, close - 1, close};
        }
        Map<Long, Candle> candles = IndicatorTestSupport.ohlc(bars);
        AdxIndicator adx = new AdxIndicator(candles, 5);
        Long last = IndicatorTestSupport.time(39);

        assertTrue(adx.getAdx().getValue(last) != null);
        assertTrue(DecimalUtils.gt(adx.getPlusDi().getValue(last), adx.getMinusDi().getValue(last)));
        assertTrue(DecimalUtils.gt(adx.getAdx().getValue(last), DecimalUtils.ZERO));
    }
}
