package com.gantenx.nethuns;

import static com.gantenx.nethuns.commons.enums.From.CSV;
import static com.gantenx.nethuns.commons.enums.From.FUTU;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.source.binance.restful.BinanceService;
import com.gantenx.nethuns.source.futu.FutuService;

public class DefaultMarketData implements MarketData {

    @Override
    public Map<Long, Candle> getKLineMap(Symbol symbol, Period period, long startTime, long endTime) {
        return CandleService.getKLineMap(symbol, period, startTime, endTime);
    }

    @Override
    public double getLastPrice(Symbol symbol) {
        if (FUTU.equals(symbol.getFrom())) {
            return FutuService.getLastPrice(symbol.getPath());
        }
        if (CSV.equals(symbol.getFrom())) {
            return lastClose(getKLineMap(symbol, Period.CSV, 0L, System.currentTimeMillis()), symbol);
        }
        return BinanceService.getLastPrice(symbol.getPath());
    }

    private static double lastClose(Map<Long, Candle> klineMap, Symbol symbol) {
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("No candle available for last price: " + symbol);
        }
        List<Long> timestamps = new ArrayList<>(klineMap.keySet());
        timestamps.sort(Long::compareTo);
        return klineMap.get(timestamps.get(timestamps.size() - 1)).getClose();
    }
}
