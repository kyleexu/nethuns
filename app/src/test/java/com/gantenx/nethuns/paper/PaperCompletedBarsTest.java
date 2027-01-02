package com.gantenx.nethuns.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

class PaperCompletedBarsTest {

    @Test
    void ignoresIncompleteIntradayBars() {
        long now = 1_704_067_260_000L;
        long closed = now - Period.M_1.getMillisecond();
        long open = now - 30_000L;
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        bars.put(closed, candle(closed, 10));
        bars.put(open, candle(open, 11));

        Map<Long, Candle> completed = PaperSessionService.completedBars(bars, Period.M_1, now);
        assertTrue(completed.containsKey(closed));
        assertFalse(completed.containsKey(open));
        assertEquals(1, completed.size());
    }

    @Test
    void ignoresIncompleteDailyBars() {
        long today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long yesterday = today - 24L * 3600 * 1000;
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        bars.put(yesterday, candle(yesterday, 10));
        bars.put(today, candle(today, 11));

        Map<Long, Candle> completed = PaperSessionService.completedBars(bars, Period.D_1, today + 12L * 3600 * 1000);
        assertTrue(completed.containsKey(yesterday));
        assertFalse(completed.containsKey(today));
        assertEquals(1, completed.size());
    }

    private static Candle candle(long timestamp, int close) {
        return new Candle(timestamp, DecimalUtils.of(close), DecimalUtils.of(close), DecimalUtils.of(close),
                DecimalUtils.of(close), DecimalUtils.ONE);
    }
}
