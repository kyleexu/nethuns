package com.gantenx.nethuns.engine.indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.model.Candle;

class RsiCalculatorTest {

    @Test
    void risingClosesProduceMaximumRsi() {
        Map<Long, Candle> candles = new LinkedHashMap<>();
        long timestamp = 1_704_067_200_000L;
        for (int i = 0; i < Constants.RSI_PERIOD + 3; i++) {
            double close = 100.0 + i;
            candles.put(timestamp, new Candle(timestamp, close, close, close, close, 1.0));
            timestamp += 86_400_000L;
        }

        Map<Long, Double> rsi = RsiCalculator.calculateRSI(candles);
        assertTrue(rsi.size() >= 1);
        for (Double value : rsi.values()) {
            assertEquals(100.0, value, 1e-9);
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
            double close = 100.0 + i;
            candles.put(timestamp, new Candle(timestamp, close, close, close, close, 1.0));
            timestamp += 86_400_000L;
        }

        Map<Long, Double> rsi = RsiCalculator.calculateRSI(candles, 3);
        assertEquals(3, rsi.size());
        for (Double value : rsi.values()) {
            assertEquals(100.0, value, 1e-9);
        }
        assertEquals(3, new RsiIndicator(candles, 3).getPeriod());
    }
}
