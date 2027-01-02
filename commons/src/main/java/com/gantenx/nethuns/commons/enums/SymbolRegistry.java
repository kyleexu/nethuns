package com.gantenx.nethuns.commons.enums;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * In-memory view of symbols loaded from the database.
 * Market adapters read this list; they do not keep their own catalog.
 */
public final class SymbolRegistry {

    private static volatile List<Symbol> symbols = Collections.emptyList();

    private SymbolRegistry() {}

    public static void replaceAll(List<Symbol> next) {
        if (next == null || next.isEmpty()) {
            symbols = Collections.emptyList();
            return;
        }
        symbols = Collections.unmodifiableList(new ArrayList<Symbol>(next));
    }

    public static List<Symbol> all() {
        return symbols;
    }

    public static Symbol findByPathOrName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String wanted = raw.trim();
        for (Symbol symbol : symbols) {
            if (wanted.equalsIgnoreCase(symbol.getPath()) || wanted.equalsIgnoreCase(symbol.name())) {
                return symbol;
            }
        }
        return null;
    }

    public static Symbol findByName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (Symbol symbol : symbols) {
            if (wanted.equals(symbol.name())) {
                return symbol;
            }
        }
        return null;
    }
}
