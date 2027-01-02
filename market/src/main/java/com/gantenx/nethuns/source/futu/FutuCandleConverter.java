package com.gantenx.nethuns.source.futu;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class FutuCandleConverter {

    private FutuCandleConverter() {}

    public static List<Candle> toCandles(List<FutuKlineResponse.Bar> bars, Period period, int volumePrecision) {
        List<Candle> candles = new ArrayList<>();
        if (bars == null) {
            return candles;
        }
        BigDecimal volumeDivisor = BigDecimal.TEN.pow(Math.max(volumePrecision, 0));
        for (FutuKlineResponse.Bar bar : bars) {
            if (bar == null || bar.getOpen() == null || bar.getClose() == null) {
                continue;
            }
            long timestamp = resolveTimestamp(bar, period);
            Candle candle = new Candle(timestamp);
            candle.setOpen(bar.getOpen());
            candle.setHigh(bar.getHigh() == null ? bar.getOpen() : bar.getHigh());
            candle.setLow(bar.getLow() == null ? bar.getOpen() : bar.getLow());
            candle.setClose(bar.getClose());
            candle.setVolume(bar.getVolume() == null ? DecimalUtils.ZERO : DecimalUtils.divide(bar.getVolume(), volumeDivisor));
            candles.add(candle);
        }
        return candles;
    }

    static long resolveTimestamp(FutuKlineResponse.Bar bar, Period period) {
        if (isDailyOrAbove(period) && bar.getDate() != null) {
            return DateUtils.getTimestamp(String.valueOf(bar.getDate()));
        }
        if (bar.getTimeKey() != null) {
            return bar.getTimeKey();
        }
        throw new IllegalArgumentException("Futu kline bar missing timestamp");
    }

    public static boolean isDailyOrAbove(Period period) {
        return period == Period.D_1 || period == Period.W_1 || period == Period.MON_1 || period == Period.CSV;
    }
}
