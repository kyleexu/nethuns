package com.gantenx.nethuns.commons.enums;

import java.util.Locale;
import java.util.Objects;

/**
 * A listed instrument. Instances are built from database rows, not from a fixed enum.
 */
public final class Symbol {

    private final String name;
    private final String base;
    private final String quote;
    private final From from;
    private final String path;

    public Symbol(String name, String base, String quote, String source) {
        this.from = From.valueOf(require(source, "source").toUpperCase(Locale.ROOT));
        this.name = normalizeName(require(name, "symbol"), this.from);
        this.base = require(base, "base").toUpperCase(Locale.ROOT);
        this.quote = require(quote, "quote").toUpperCase(Locale.ROOT);
        this.path = pathOf(this.name, this.base, this.quote, this.from);
    }

    public String name() {
        return name;
    }

    public String getName() {
        return name;
    }

    public String getBase() {
        return base;
    }

    public String getQuote() {
        return quote;
    }

    public From getFrom() {
        return from;
    }

    public String getPath() {
        return path;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Symbol)) {
            return false;
        }
        return name.equals(((Symbol) other).name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }

    static String pathOf(String name, String base, String quote, From from) {
        if (from == From.BINANCE) {
            return base + quote;
        }
        if (StockSymbols.isHongKong(name)) {
            return StockSymbols.futuHongKongPath(name);
        }
        return "US." + StockSymbols.normalizeUsSymbol(name);
    }

    private static String normalizeName(String raw, From from) {
        if (from == From.BINANCE) {
            return raw.toUpperCase(Locale.ROOT);
        }
        if (StockSymbols.isHongKong(raw)) {
            return StockSymbols.normalizeHongKongSymbol(raw);
        }
        return StockSymbols.normalizeUsSymbol(raw);
    }

    private static String require(String raw, String label) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return raw.trim();
    }
}
