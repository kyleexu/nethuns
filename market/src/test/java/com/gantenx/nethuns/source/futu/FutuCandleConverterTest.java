package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.google.gson.Gson;

class FutuCandleConverterTest {

    @Test
    void dailyBarsUseUtcDateTimestampToMatchBacktestRange() {
        FutuKlineResponse.Bar bar = new Gson().fromJson(
                "{\"date\":20240102,\"time_key\":1704171600000,\"open\":405.84,\"high\":406.09,\"low\":400.24,\"close\":402.59,\"volume\":58026946}",
                FutuKlineResponse.Bar.class);

        Candle candle = FutuCandleConverter.toCandles(Collections.singletonList(bar), Period.D_1, 0).get(0);

        assertEquals(DateUtils.getTimestamp("20240102"), candle.getTimestamp());
        assertEquals(0, DecimalUtils.of("405.84").compareTo(candle.getOpen()));
        assertEquals(0, DecimalUtils.of("402.59").compareTo(candle.getClose()));
        assertEquals(0, DecimalUtils.of("58026946").compareTo(candle.getVolume()));
    }

    @Test
    void minuteBarsKeepExchangeTimeKey() {
        FutuKlineResponse.Bar bar = new Gson().fromJson(
                "{\"date\":20240102,\"time_key\":1704171600000,\"open\":1,\"high\":1,\"low\":1,\"close\":1,\"volume\":10}",
                FutuKlineResponse.Bar.class);

        Candle candle = FutuCandleConverter.toCandles(Collections.singletonList(bar), Period.M_15, 0).get(0);
        assertEquals(1704171600000L, candle.getTimestamp());
    }
}
