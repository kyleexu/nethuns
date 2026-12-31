package com.gantenx.nethuns.commons.enums;

import java.util.HashMap;
import java.util.Map;

public enum Series {
    QQQ, TQQQ, SQQQ, SPY, AAPL, MSFT, NVDA, TSLA, AMZN, GOOGL, META,
    HK00700, HK09988, HK03690, HK01810, HK00005, HK00941, HK01299, HK02318, HK02800,
    BTC, ETH, DOGE, PEPE, SOL, BNB, XRP, ADA, AVAX, LINK, DOT, LTC, UNI, ATOM, NEAR,
    ASSET, RSI, SUPERTREND, MACD, MACD_DETAIL, HISTOGRAM;

    private static final Map<Symbol, Series> SYMBOL_TO_SERIES_MAP = new HashMap<Symbol, Series>();

    static {
        for (Symbol symbol : Symbol.values()) {
            try {
                SYMBOL_TO_SERIES_MAP.put(symbol, Series.valueOf(symbol.getBase().name()));
            } catch (IllegalArgumentException ignored) {
                // Indicator series are not tied to a tradable symbol.
            }
        }
    }

    public static Series getSeries(Symbol symbol) {
        return SYMBOL_TO_SERIES_MAP.getOrDefault(symbol, null);
    }
}
