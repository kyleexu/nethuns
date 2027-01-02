package com.gantenx.nethuns.market;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;

/**
 * 统一行情入口。回测读历史 K 线，后续实盘也可以复用同一接口取最近行情。
 */
public interface MarketData {

    Map<Long, Candle> getKLineMap(Symbol symbol, Period period, long startTime, long endTime);

    BigDecimal getLastPrice(Symbol symbol);

    QuoteSnapshot getQuote(Symbol symbol);
}
