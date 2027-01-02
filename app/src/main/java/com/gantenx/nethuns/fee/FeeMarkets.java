package com.gantenx.nethuns.fee;

import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.symbol.model.ListedSymbol;

public final class FeeMarkets {

    public static final String US = "US";
    public static final String HK = "HK";
    public static final String CRYPTO = "CRYPTO";

    private FeeMarkets() {}

    public static String of(ListedSymbol symbol) {
        if (symbol == null) {
            return US;
        }
        if ("BINANCE".equalsIgnoreCase(symbol.getSource()) || "USDT".equalsIgnoreCase(symbol.getQuote())) {
            return CRYPTO;
        }
        if ("HKD".equalsIgnoreCase(symbol.getQuote()) || isHongKongSymbol(symbol.getSymbol())) {
            return HK;
        }
        return US;
    }

    public static String of(Symbol symbol) {
        if (symbol == null) {
            return US;
        }
        if (symbol.getFrom() == From.BINANCE) {
            return CRYPTO;
        }
        if (isHongKongSymbol(symbol.name())) {
            return HK;
        }
        return US;
    }

    private static boolean isHongKongSymbol(String raw) {
        if (raw == null) {
            return false;
        }
        String upper = raw.toUpperCase();
        return upper.endsWith(".HK") || (upper.startsWith("HK") && upper.endsWith("HKD"));
    }

    public static String require(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("market is required");
        }
        String market = raw.trim().toUpperCase();
        if (US.equals(market) || HK.equals(market) || CRYPTO.equals(market)) {
            return market;
        }
        throw new IllegalArgumentException("unsupported market: " + raw);
    }
}
