package com.gantenx.nethuns.symbol.service;

import com.gantenx.nethuns.symbol.model.ListedSymbol;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.StockSymbols;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;
import com.gantenx.nethuns.persistence.JobRepository;
import com.gantenx.nethuns.persistence.SymbolRepository;
import com.gantenx.nethuns.persistence.SymbolRow;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

@Service
public class SymbolCatalog {

    private static final Logger LOG = LoggerFactory.getLogger(SymbolCatalog.class);
    private static final Gson GSON = new Gson();
    private static final Type PERIODS_TYPE = new TypeToken<List<String>>() {}.getType();

    /** UI and backtest periods. Stored on each symbol row as a JSON array. */
    public static final List<String> DEFAULT_PERIODS = Collections.unmodifiableList(
            Arrays.asList("1m", "15m", "30m", "1h", "4h", "1d"));

    private final SymbolRepository symbols;
    private final JobRepository jobs;
    private final Object lock = new Object();
    private String catalogFingerprint = "";
    private String liveFingerprint = "";

    public SymbolCatalog(SymbolRepository symbols, JobRepository jobs) {
        this.symbols = symbols;
        this.jobs = jobs;
    }

    @PostConstruct
    public void loadFromDatabase() {
        synchronized (lock) {
            migrateLegacySymbols();
            seedDisplayNames();
            apply(list(), false);
        }
    }

    /**
     * Reloads the in-memory catalog when the database rows change.
     *
     * @return true when the live quote subscription set changed
     */
    public boolean refresh() {
        synchronized (lock) {
            seedDisplayNames();
            return apply(list(), true);
        }
    }

    public List<ListedSymbol> list() {
        return toListed(symbols.list());
    }

    public List<ListedSymbol> listEnabled() {
        return toListed(symbols.listEnabled());
    }

    public ListedSymbol find(String symbol) {
        return toListed(symbols.find(symbol));
    }

    public ListedSymbol require(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.trim().isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        String name = SymbolService.normalizeSymbol(rawSymbol);
        ListedSymbol row = find(name);
        if (row == null || !row.isEnabled()) {
            throw new IllegalArgumentException("unsupported symbol: " + name);
        }
        return row;
    }

    public Symbol requireMarketSymbol(String rawSymbol) {
        return toMarketSymbol(require(rawSymbol));
    }

    public Period requirePeriod(String rawSymbol, String rawPeriod) {
        ListedSymbol row = require(rawSymbol);
        Period period = Period.fromDesc(rawPeriod);
        if (!row.getPeriods().contains(period.getDesc())) {
            throw new IllegalArgumentException("unsupported period: " + period.getDesc());
        }
        return period;
    }

    static Symbol toMarketSymbol(ListedSymbol row) {
        return new Symbol(row.getSymbol(), row.getBase(), row.getQuote(), row.getSource());
    }

    static SymbolRow toRow(ListedSymbol symbol) {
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

    static ListedSymbol toListed(SymbolRow row) {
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

    private void seedDisplayNames() {
        for (ListedSymbol symbol : list()) {
            if (symbol.getDisplayName() != null && !symbol.getDisplayName().isEmpty()) {
                continue;
            }
            String name = SymbolDisplayNames.defaultFor(symbol.getSymbol());
            if (name == null) {
                continue;
            }
            symbols.updateDisplayName(symbol.getSymbol(), name);
        }
    }

    private void migrateLegacySymbols() {
        for (ListedSymbol symbol : list()) {
            String next = StockSymbols.canonicalFutuSymbol(symbol.getSymbol(), symbol.getSource());
            if (next == null || next.equals(symbol.getSymbol())) {
                continue;
            }
            if (find(next) != null) {
                continue;
            }
            jobs.updateSymbol(symbol.getSymbol(), next);
            symbols.rename(symbol.getSymbol(), next, next, StockSymbols.defaultQuote(next, symbol.getSource()));
        }
    }

    private boolean apply(List<ListedSymbol> rows, boolean detectChange) {
        String nextCatalog = catalogFingerprint(rows);
        String nextLive = liveFingerprint(rows);
        boolean catalogChanged = !nextCatalog.equals(catalogFingerprint);
        boolean liveChanged = !nextLive.equals(liveFingerprint);
        if (detectChange && !catalogChanged) {
            return false;
        }
        List<Symbol> loaded = new ArrayList<Symbol>();
        if (rows != null) {
            for (ListedSymbol row : rows) {
                if (row != null && row.isEnabled()) {
                    loaded.add(toMarketSymbol(row));
                }
            }
        }
        SymbolRegistry.replaceAll(loaded);
        catalogFingerprint = nextCatalog;
        liveFingerprint = nextLive;
        if (detectChange && catalogChanged) {
            LOG.info("Symbol catalog refreshed: {} symbols", Integer.valueOf(loaded.size()));
        }
        return detectChange && liveChanged;
    }

    static String catalogFingerprint(List<ListedSymbol> rows) {
        StringBuilder builder = new StringBuilder();
        if (rows == null) {
            return "";
        }
        for (ListedSymbol row : rows) {
            if (row == null) {
                continue;
            }
            builder.append(nullToEmpty(row.getSymbol())).append('|');
            builder.append(nullToEmpty(row.getBase())).append('|');
            builder.append(nullToEmpty(row.getQuote())).append('|');
            builder.append(nullToEmpty(row.getSource())).append('|');
            builder.append(row.getPeriods()).append('|');
            builder.append(row.isEnabled()).append('|');
            builder.append(nullToEmpty(row.getDisplayName())).append('\n');
        }
        return builder.toString();
    }

    static String liveFingerprint(List<ListedSymbol> rows) {
        StringBuilder builder = new StringBuilder();
        if (rows == null) {
            return "";
        }
        for (ListedSymbol row : rows) {
            if (row == null || !row.isEnabled()) {
                continue;
            }
            Symbol symbol = toMarketSymbol(row);
            builder.append(symbol.getFrom().name()).append('|');
            builder.append(symbol.getPath()).append('\n');
        }
        return builder.toString();
    }

    private static List<ListedSymbol> toListed(List<SymbolRow> rows) {
        List<ListedSymbol> symbols = new ArrayList<ListedSymbol>();
        for (SymbolRow row : rows) {
            symbols.add(toListed(row));
        }
        return symbols;
    }

    private static List<String> parsePeriods(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<String>();
        }
        List<String> periods = GSON.fromJson(raw, PERIODS_TYPE);
        return periods == null ? new ArrayList<String>() : periods;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
