package com.gantenx.nethuns.symbol;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;

@Service
public class SymbolCatalog {

    /** UI and backtest periods. Stored on each symbol row as a JSON array. */
    public static final List<String> DEFAULT_PERIODS = Collections.unmodifiableList(
            Arrays.asList("1m", "15m", "30m", "1h", "4h", "1d"));

    private final SymbolRepository repository;

    public SymbolCatalog(SymbolRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    public void seedMissing() {
        int order = 0;
        for (Symbol symbol : Symbol.values()) {
            if (repository.find(symbol.name()) == null) {
                ListedSymbol row = new ListedSymbol();
                row.setSymbol(symbol.name());
                row.setBase(symbol.getBase().name());
                row.setQuote(symbol.getQuote().name());
                row.setSource(symbol.getFrom().name());
                row.setPeriods(DEFAULT_PERIODS);
                row.setSortOrder(order);
                repository.insert(row);
            }
            order++;
        }
    }

    public List<ListedSymbol> list() {
        return repository.list();
    }

    public ListedSymbol require(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.trim().isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        String name = rawSymbol.trim().toUpperCase();
        ListedSymbol row = repository.find(name);
        if (row == null) {
            throw new IllegalArgumentException("unsupported symbol: " + name);
        }
        return row;
    }

    public Symbol requireMarketSymbol(String rawSymbol) {
        ListedSymbol row = require(rawSymbol);
        try {
            return Symbol.valueOf(row.getSymbol());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unsupported symbol: " + row.getSymbol());
        }
    }

    public Period requirePeriod(String rawSymbol, String rawPeriod) {
        ListedSymbol row = require(rawSymbol);
        Period period = Period.fromDesc(rawPeriod);
        if (!row.getPeriods().contains(period.getDesc())) {
            throw new IllegalArgumentException("unsupported period: " + period.getDesc());
        }
        return period;
    }
}
