package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.persistence.SymbolRow;
import com.gantenx.nethuns.model.symbol.ListedSymbol;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class SymbolConverter {

    private static final Gson GSON = new Gson();
    private static final Type PERIODS_TYPE = new TypeToken<List<String>>() {}.getType();

    public static List<ListedSymbol> toListed(List<SymbolRow> rows) {
        List<ListedSymbol> symbols = new ArrayList<ListedSymbol>();
        for (SymbolRow row : rows) {
            symbols.add(toListed(row));
        }
        return symbols;
    }

    public static SymbolRow toRow(ListedSymbol symbol) {
        SymbolRow row = new SymbolRow();
        row.setSymbol(symbol.getSymbol());
        row.setBase(symbol.getBase());
        row.setQuote(symbol.getQuote());
        row.setSource(symbol.getSource());
        row.setPeriods(GSON.toJson(symbol.getPeriods()));
        row.setEnabled(symbol.isEnabled() ? 1 : 0);
        row.setDisplayName(symbol.getDisplayName());
        return row;
    }

    public static ListedSymbol toListed(SymbolRow row) {
        if (row == null) {
            return null;
        }
        ListedSymbol symbol = new ListedSymbol();
        symbol.setSymbol(row.getSymbol());
        symbol.setBase(row.getBase());
        symbol.setQuote(row.getQuote());
        symbol.setSource(row.getSource());
        symbol.setPeriods(parsePeriods(row.getPeriods()));
        symbol.setEnabled(row.getEnabled() != 0);
        symbol.setDisplayName(row.getDisplayName() == null ? "" : row.getDisplayName());
        return symbol;
    }

    private static List<String> parsePeriods(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<String>();
        }
        List<String> periods = GSON.fromJson(raw, PERIODS_TYPE);
        return periods == null ? new ArrayList<String>() : periods;
    }
}
