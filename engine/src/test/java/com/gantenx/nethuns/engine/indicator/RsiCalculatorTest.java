package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

class RsiCalculatorTest {

    @Test
    void risingClosesProduceMaximumRsi() {
        Map<Long, Candle> candles = new LinkedHashMap<>();
        long timestamp = 1_704_067_200_000L;
        for (int i = 0; i < Constants.RSI_PERIOD + 3; i++) {
            long close = 100 + i;
            candles.put(timestamp, new Candle(timestamp, close, close, close, close, 1));
            timestamp += 86_400_000L;
        }

        Map<Long, BigDecimal> rsi = RsiCalculator.calculateRSI(candles);
        assertTrue(rsi.size() >= 1);
        for (BigDecimal value : rsi.values()) {
            assertEquals(0, DecimalUtils.HUNDRED.compareTo(value));
        }
    }

    @Test
    void insufficientDataReturnsEmptyMap() {
        Map<Long, Candle> candles = new LinkedHashMap<>();
        candles.put(1_704_067_200_000L, new Candle(1_704_067_200_000L, 1, 1, 1, 1, 1));
        assertTrue(RsiCalculator.calculateRSI(candles).isEmpty());
    }

    @Test
    void customPeriodChangesWarmupLength() {
        Map<Long, Candle> candles = new LinkedHashMap<>();
        long timestamp = 1_704_067_200_000L;
        for (int i = 0; i < 6; i++) {
            long close = 100 + i;
            candles.put(timestamp, new Candle(timestamp, close, close, close, close, 1));
            timestamp += 86_400_000L;
        }

        Map<Long, BigDecimal> rsi = RsiCalculator.calculateRSI(candles, 3);
        assertEquals(3, rsi.size());
        for (BigDecimal value : rsi.values()) {
            assertEquals(0, DecimalUtils.HUNDRED.compareTo(value));
        }
        assertEquals(3, new RsiIndicator(candles, 3).getPeriod());
    }
}
