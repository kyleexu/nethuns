package com.gantenx.nethuns.commons.enums;

import static com.gantenx.nethuns.commons.enums.Currency.*;
import static com.gantenx.nethuns.commons.enums.From.BINANCE;
import static com.gantenx.nethuns.commons.enums.From.FUTU;

public enum Symbol {
    QQQUSD(QQQ, USD, FUTU, "US.QQQ"),
    TQQQUSD(TQQQ, USD, FUTU, "US.TQQQ"),
    SQQQUSD(SQQQ, USD, FUTU, "US.SQQQ"),
    SPYUSD(SPY, USD, FUTU, "US.SPY"),
    AAPLUSD(AAPL, USD, FUTU, "US.AAPL"),
    MSFTUSD(MSFT, USD, FUTU, "US.MSFT"),
    NVDAUSD(NVDA, USD, FUTU, "US.NVDA"),
    TSLAUSD(TSLA, USD, FUTU, "US.TSLA"),
    AMZNUSD(AMZN, USD, FUTU, "US.AMZN"),
    GOOGLUSD(GOOGL, USD, FUTU, "US.GOOGL"),
    METAUSD(META, USD, FUTU, "US.META"),
    HK00700HKD(HK00700, HKD, FUTU, "HK.00700"),
    HK09988HKD(HK09988, HKD, FUTU, "HK.09988"),
    HK03690HKD(HK03690, HKD, FUTU, "HK.03690"),
    HK01810HKD(HK01810, HKD, FUTU, "HK.01810"),
    HK00005HKD(HK00005, HKD, FUTU, "HK.00005"),
    HK00941HKD(HK00941, HKD, FUTU, "HK.00941"),
    HK01299HKD(HK01299, HKD, FUTU, "HK.01299"),
    HK02318HKD(HK02318, HKD, FUTU, "HK.02318"),
    HK02800HKD(HK02800, HKD, FUTU, "HK.02800"),
    BTCUSDT(BTC, USDT, BINANCE, null),
    ETHUSDT(ETH, USDT, BINANCE, null),
    DOGEUSDT(DOGE, USDT, BINANCE, null),
    PEPEUSDT(PEPE, USDT, BINANCE, null),
    SOLUSDT(SOL, USDT, BINANCE, null),
    BNBUSDT(BNB, USDT, BINANCE, null),
    XRPUSDT(XRP, USDT, BINANCE, null),
    ADAUSDT(ADA, USDT, BINANCE, null),
    AVAXUSDT(AVAX, USDT, BINANCE, null),
    LINKUSDT(LINK, USDT, BINANCE, null),
    DOTUSDT(DOT, USDT, BINANCE, null),
    LTCUSDT(LTC, USDT, BINANCE, null),
    UNIUSDT(UNI, USDT, BINANCE, null),
    ATOMUSDT(ATOM, USDT, BINANCE, null),
    NEARUSDT(NEAR, USDT, BINANCE, null);

    private final Currency base;
    private final Currency quote;
    private final From from;
    private final String path;

    Symbol(Currency base, Currency quote, From from, String path) {
        this.base = base;
        this.quote = quote;
        this.from = from;
        if (from.equals(BINANCE)) {
            this.path = this.getBinanceSymbol();
        } else {
            this.path = path;
        }
    }

    public Currency getBase() {
        return base;
    }

    public From getFrom() {
        return from;
    }

    public Currency getQuote() {
        return quote;
    }

    private String getBinanceSymbol() {
        return base.getUpperName() + quote.getUpperName();
    }

    public String getPath() {
        return path;
    }

    public static Symbol toSymbol(Currency base, Currency quote) {
        for (Symbol value : Symbol.values()) {
            if (value.getBase().equals(base) && value.getQuote().equals(quote)) {
                return value;
            }
        }
        throw new RuntimeException("symbol not found: " + base + "-" + quote);
    }
}
