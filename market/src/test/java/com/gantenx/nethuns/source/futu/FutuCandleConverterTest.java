package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.google.gson.Gson;

class FutuCandleConverterTest {

    @Test
    void dailyBarsUseUtcDateTimestampToMatchBacktestRange() {
        FutuKlineResponse.Bar bar = new Gson().fromJson(
                "{\"date\":20240102,\"time_key\":1704171600000,\"open\":405.84,\"high\":406.09,\"low\":400.24,\"close\":402.59,\"volume\":58026946}",
                FutuKlineResponse.Bar.class);

        Candle candle = FutuCandleConverter.toCandles(Collections.singletonList(bar), Period.D_1, 0).get(0);

        assertEquals(DateUtils.getTimestamp("20240102"), candle.getTimestamp());
        assertEquals(405.84, candle.getOpen(), 1e-9);
        assertEquals(402.59, candle.getClose(), 1e-9);
        assertEquals(58026946.0, candle.getVolume(), 1e-9);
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
