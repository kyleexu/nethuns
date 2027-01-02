package com.gantenx.nethuns.engine.provider;

import java.util.HashMap;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;

/**
 * 可追加的 K 线价格源。仿真盘按新 bar 推进时使用，成交价仍取当前 bar 开盘价。
 */
public class MutableKlinePriceProvider implements PriceProvider {

    private final Map<Symbol, Map<Long, Candle>> klineMap = new HashMap<>();

    public void put(Symbol symbol, Candle candle) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        if (candle == null) {
            throw new IllegalArgumentException("Candle cannot be null");
        }
        Map<Long, Candle> symbolKlines = klineMap.get(symbol);
        if (symbolKlines == null) {
            symbolKlines = new HashMap<>();
            klineMap.put(symbol, symbolKlines);
        }
        symbolKlines.put(candle.getTimestamp(), candle);
    }

    @Override
    public java.math.BigDecimal getPrice(Symbol symbol, long timestamp) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        Map<Long, Candle> symbolKlines = klineMap.get(symbol);
        if (symbolKlines == null) {
            throw new IllegalArgumentException("No kline data for symbol: " + symbol);
        }
        Candle candle = symbolKlines.get(timestamp);
        if (candle == null) {
            throw new IllegalArgumentException(String.format("No kline data for symbol: %s at timestamp: %s", symbol,
                    DateUtils.getDate(timestamp)));
        }
        return candle.getOpen();
    }

    public java.math.BigDecimal getClose(Symbol symbol, long timestamp) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        Map<Long, Candle> symbolKlines = klineMap.get(symbol);
        if (symbolKlines == null) {
            throw new IllegalArgumentException("No kline data for symbol: " + symbol);
        }
        Candle candle = symbolKlines.get(timestamp);
        if (candle == null) {
            throw new IllegalArgumentException(String.format("No kline data for symbol: %s at timestamp: %s", symbol,
                    DateUtils.getDate(timestamp)));
        }
        return candle.getClose();
    }

    @Override
    public boolean hasPrice(Symbol symbol) {
        if (symbol == null) {
            return false;
        }
        Map<Long, Candle> symbolKlines = klineMap.get(symbol);
        return symbolKlines != null && !symbolKlines.isEmpty();
    }

    @Override
    public boolean hasPrice(Symbol symbol, long timestamp) {
        if (symbol == null) {
            return false;
        }
        Map<Long, Candle> symbolKlines = klineMap.get(symbol);
        return symbolKlines != null && symbolKlines.containsKey(timestamp);
    }
}
