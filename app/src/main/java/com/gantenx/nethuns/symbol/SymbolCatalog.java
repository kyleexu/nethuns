package com.gantenx.nethuns.symbol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;

@Service
public class SymbolCatalog {

    private static final Logger LOG = LoggerFactory.getLogger(SymbolCatalog.class);

    /** UI and backtest periods. Stored on each symbol row as a JSON array. */
    public static final List<String> DEFAULT_PERIODS = Collections.unmodifiableList(
            Arrays.asList("1m", "15m", "30m", "1h", "4h", "1d"));

    private final SymbolRepository repository;
    private final Object lock = new Object();
    private String catalogFingerprint = "";
    private String liveFingerprint = "";

    public SymbolCatalog(SymbolRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    public void loadFromDatabase() {
        synchronized (lock) {
            repository.migrateLegacySymbols();
            repository.seedDisplayNames();
            apply(repository.list(), false);
        }
    }

    /**
     * Reloads the in-memory catalog when the database rows change.
     *
     * @return true when the live quote subscription set changed
     */
    public boolean refresh() {
        synchronized (lock) {
            repository.seedDisplayNames();
            return apply(repository.list(), true);
        }
    }

    public List<ListedSymbol> listEnabled() {
        return repository.listEnabled();
    }

    public ListedSymbol require(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.trim().isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        String name = SymbolService.normalizeSymbol(rawSymbol);
        ListedSymbol row = repository.find(name);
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

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
