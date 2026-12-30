package com.gantenx.nethuns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.utils.CsvUtils;
import com.gantenx.nethuns.commons.utils.DateUtils;

class CsvOpenDayTest {

    @Test
    void openDayFileKeepsFirstTradingDay() {
        long start = DateUtils.getTimestamp("19990310");
        long end = DateUtils.getTimestamp("19990312");
        List<Long> days = CsvUtils.getOpenDayList(start, end);

        assertFalse(days.isEmpty());
        assertEquals(start, days.get(0));
        assertEquals(DateUtils.getTimestamp("19990311"), days.get(1));
    }
}
