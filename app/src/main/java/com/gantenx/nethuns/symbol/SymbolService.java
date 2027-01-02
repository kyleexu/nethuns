package com.gantenx.nethuns.symbol;

import com.gantenx.nethuns.model.symbol.ListedSymbol;
import com.gantenx.nethuns.model.symbol.SymbolWriteRequest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.StockSymbols;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.model.converter.SymbolConverter;
import com.gantenx.nethuns.persistence.SymbolRepository;
import org.springframework.beans.factory.annotation.Value;

@Service
public class SymbolService {

    private final SymbolRepository symbols;
    private final SymbolCatalog catalog;
    private final boolean streamEnabled;

    public SymbolService(SymbolRepository symbols, SymbolCatalog catalog,
            @Value("${nethuns.market.stream:true}") boolean streamEnabled) {
        this.symbols = symbols;
        this.catalog = catalog;
        this.streamEnabled = streamEnabled;
    }

    public List<ListedSymbol> list(boolean includeDisabled) {
        return includeDisabled ? catalog.list() : catalog.listEnabled();
    }

    public ListedSymbol create(SymbolWriteRequest request) {
        ListedSymbol symbol = normalize(request, null);
        if (catalog.find(symbol.getSymbol()) != null) {
            throw new IllegalArgumentException("symbol already exists: " + symbol.getSymbol());
        }
        symbols.insert(SymbolConverter.toRow(symbol));
        publishCatalog();
        return catalog.find(symbol.getSymbol());
    }

    public ListedSymbol update(String rawId, SymbolWriteRequest request) {
        String id = normalizeSymbol(rawId);
        ListedSymbol existing = catalog.find(id);
        if (existing == null) {
            throw new IllegalArgumentException("symbol not found: " + id);
        }
        ListedSymbol symbol = normalize(request, id);
        if (request.getEnabled() == null) {
            symbol.setEnabled(existing.isEnabled());
        }
        if (request.getDisplayName() == null) {
            symbol.setDisplayName(existing.getDisplayName());
        }
        symbols.update(SymbolConverter.toRow(symbol));
        publishCatalog();
        return catalog.find(id);
    }

    public void delete(String rawId) {
        String id = normalizeSymbol(rawId);
        if (catalog.find(id) == null) {
            throw new IllegalArgumentException("symbol not found: " + id);
        }
        symbols.delete(id);
        publishCatalog();
    }

    private void publishCatalog() {
        boolean liveChanged = catalog.refresh();
        if (liveChanged && streamEnabled) {
            MarketStreamSupervisor.get().reload();
        }
    }

    static ListedSymbol normalize(SymbolWriteRequest request, String fixedSymbol) {
        if (request == null) {
            throw new IllegalArgumentException("request body is required");
        }
        String symbol = fixedSymbol != null ? fixedSymbol : normalizeSymbol(request.getSymbol());
        String base = trimRequired(request.getBase(), "base is required");
        String quote = trimRequired(request.getQuote(), "quote is required");
        String source = trimRequired(request.getSource(), "source is required").toUpperCase(Locale.ROOT);
        try {
            From.valueOf(source);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("unsupported source: " + source);
        }
        List<String> periods = normalizePeriods(request.getPeriods());
        boolean enabled = request.getEnabled() == null || request.getEnabled().booleanValue();
        ListedSymbol row = new ListedSymbol();
        row.setSymbol(symbol);
        row.setBase(base);
        row.setQuote(quote);
        row.setSource(source);
        row.setPeriods(periods);
        row.setEnabled(enabled);
        row.setDisplayName(normalizeDisplayName(request.getDisplayName()));
        applyListedStockDefaults(row);
        return row;
    }

    static String normalizeDisplayName(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim();
    }

    static void applyListedStockDefaults(ListedSymbol row) {
        if (row == null || !From.FUTU.name().equalsIgnoreCase(row.getSource())) {
            return;
        }
        String symbol = normalizeSymbol(row.getSymbol());
        row.setSymbol(symbol);
        row.setBase(symbol);
        String quote = StockSymbols.defaultQuote(symbol, row.getSource());
        if (quote != null) {
            row.setQuote(quote);
        }
    }

    static List<String> normalizePeriods(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<String>(SymbolCatalog.DEFAULT_PERIODS);
        }
        Set<String> unique = new LinkedHashSet<String>();
        for (String period : raw) {
            if (period == null || period.trim().isEmpty()) {
                continue;
            }
            String desc = period.trim();
            try {
                Period.fromDesc(desc);
            } catch (IllegalArgumentException error) {
                throw new IllegalArgumentException("unsupported period: " + desc);
            }
            unique.add(desc);
        }
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("periods is required");
        }
        return new ArrayList<String>(unique);
    }

    static String normalizeSymbol(String raw) {
        String upper = trimRequired(raw, "symbol is required").toUpperCase(Locale.ROOT);
        if (StockSymbols.isHongKong(upper)) {
            return StockSymbols.normalizeHongKongSymbol(upper);
        }
        if (StockSymbols.isLegacyUs(upper)) {
            return StockSymbols.normalizeUsSymbol(upper);
        }
        return upper;
    }

    private static String trimRequired(String raw, String message) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return raw.trim();
    }
}