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
        this.name = require(name, "symbol").toUpperCase(Locale.ROOT);
        this.base = require(base, "base").toUpperCase(Locale.ROOT);
        this.quote = require(quote, "quote").toUpperCase(Locale.ROOT);
        this.from = From.valueOf(require(source, "source").toUpperCase(Locale.ROOT));
        this.path = pathOf(this.base, this.quote, this.from);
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

    static String pathOf(String base, String quote, From from) {
        if (from == From.BINANCE) {
            return base + quote;
        }
        if (base.startsWith("HK") && base.length() > 2) {
            return "HK." + base.substring(2);
        }
        return "US." + base;
    }

    private static String require(String raw, String label) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return raw.trim();
    }
}
