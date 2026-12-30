package com.gantenx.nethuns;

import java.util.Map;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;

public class DefaultMarketData implements MarketData {

    @Override
    public Map<Long, Candle> getKLineMap(Symbol symbol, Period period, long startTime, long endTime) {
        return CandleService.getKLineMap(symbol, period, startTime, endTime);
    }
}
