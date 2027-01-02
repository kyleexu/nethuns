package com.gantenx.nethuns.job.service;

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
import com.gantenx.nethuns.job.JobService;

class PaperCompletedBarsTest {

    @Test
    void ignoresIncompleteBars() {
        long now = 1_704_067_260_000L;
        long closedMinute = now - Period.M_1.getMillisecond();
        long openMinute = now - 30_000L;
        Map<Long, Candle> minutes = new TreeMap<Long, Candle>();
        minutes.put(closedMinute, candle(closedMinute, 10));
        minutes.put(openMinute, candle(openMinute, 11));
        Map<Long, Candle> completedMinutes = JobService.completedBars(minutes, Period.M_1, now);
        assertTrue(completedMinutes.containsKey(closedMinute));
        assertFalse(completedMinutes.containsKey(openMinute));
        assertEquals(1, completedMinutes.size());

        long today = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long yesterday = today - 24L * 3600 * 1000;
        Map<Long, Candle> days = new TreeMap<Long, Candle>();
        days.put(yesterday, candle(yesterday, 10));
        days.put(today, candle(today, 11));
        Map<Long, Candle> completedDays = JobService.completedBars(days, Period.D_1, today + 12L * 3600 * 1000);
        assertTrue(completedDays.containsKey(yesterday));
        assertFalse(completedDays.containsKey(today));
        assertEquals(1, completedDays.size());
    }

    private static Candle candle(long timestamp, int close) {
        return new Candle(timestamp, DecimalUtils.of(close), DecimalUtils.of(close), DecimalUtils.of(close),
                DecimalUtils.of(close), DecimalUtils.ONE);
    }
}
