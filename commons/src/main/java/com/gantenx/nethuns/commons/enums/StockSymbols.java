package com.gantenx.nethuns.commons.enums;

import java.util.Locale;

/** Display and market-data codes for FUTU-listed stocks. */
public final class StockSymbols {

    private static final String HK_SUFFIX = ".HK";

    private StockSymbols() {}

    public static boolean isCrypto(From source, String quote) {
        return source == From.BINANCE || "USDT".equalsIgnoreCase(quote);
    }

    public static boolean isHongKong(String symbol) {
        if (symbol == null || symbol.isEmpty()) {
            return false;
        }
        String upper = symbol.toUpperCase(Locale.ROOT);
        if (upper.endsWith(HK_SUFFIX)) {
            return true;
        }
        return upper.startsWith("HK") && upper.endsWith("HKD") && upper.length() > 5;
    }

    public static boolean isLegacyUs(String symbol) {
        if (symbol == null) {
            return false;
        }
        String upper = symbol.toUpperCase(Locale.ROOT);
        return upper.endsWith("USD") && !upper.endsWith("USDT") && !upper.endsWith("HKD");
    }

    /**
     * Canonical nethuns symbol id for a FUTU row, or null when already canonical.
     */
    public static String canonicalFutuSymbol(String symbol, String source) {
        if (symbol == null || !"FUTU".equalsIgnoreCase(source)) {
            return null;
        }
        String upper = symbol.trim().toUpperCase(Locale.ROOT);
        String next;
        if (isHongKong(upper)) {
            next = normalizeHongKongSymbol(upper);
        } else if (isLegacyUs(upper)) {
            next = stripUsSuffix(upper);
        } else {
            return null;
        }
        return next.equals(upper) ? null : next;
    }

    public static String normalizeListedSymbol(String raw) {
        String trimmed = require(raw);
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.endsWith(HK_SUFFIX)) {
            return normalizeHongKongSymbol(upper);
        }
        return upper;
    }

    public static String normalizeUsSymbol(String raw) {
        String upper = require(raw).toUpperCase(Locale.ROOT);
        if (isLegacyUs(upper)) {
            return stripUsSuffix(upper);
        }
        return upper;
    }

    public static String normalizeHongKongSymbol(String raw) {
        String upper = require(raw).toUpperCase(Locale.ROOT);
        if (upper.endsWith(HK_SUFFIX)) {
            String digits = upper.substring(0, upper.length() - HK_SUFFIX.length());
            return formatHongKongDisplayDigits(digits) + HK_SUFFIX;
        }
        if (upper.startsWith("HK") && upper.endsWith("HKD") && upper.length() > 5) {
            String digits = upper.substring(2, upper.length() - 3);
            return formatHongKongDisplayDigits(digits) + HK_SUFFIX;
        }
        throw new IllegalArgumentException("invalid Hong Kong symbol: " + raw);
    }

    /** Futu quote path e.g. {@code HK.00700} from {@code 700.HK}. */
    public static String futuHongKongPath(String symbol) {
        String display = normalizeHongKongSymbol(symbol);
        int code = Integer.parseInt(display.substring(0, display.length() - HK_SUFFIX.length()));
        return "HK." + String.format(Locale.ROOT, "%05d", code);
    }

    static String formatHongKongDisplayDigits(String rawDigits) {
        String digits = require(rawDigits).replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            throw new IllegalArgumentException("Hong Kong code is required");
        }
        int value = Integer.parseInt(digits);
        String minimal = String.valueOf(value);
        if (minimal.length() < 3) {
            return String.format(Locale.ROOT, "%03d", value);
        }
        return minimal;
    }

    public static String defaultQuote(String symbol, String source) {
        if ("BINANCE".equalsIgnoreCase(source)) {
            return null;
        }
        if (isHongKong(symbol)) {
            return "HKD";
        }
        return "USD";
    }

    private static String stripUsSuffix(String upper) {
        return upper.substring(0, upper.length() - 3);
    }

    private static String require(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        return raw.trim();
    }
}