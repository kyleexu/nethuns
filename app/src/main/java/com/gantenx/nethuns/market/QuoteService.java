package com.gantenx.nethuns.market;

import java.math.BigDecimal;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.symbol.SymbolCatalog;

@Service
public class QuoteService {

    private static final long CACHE_MS = 1000L;

    private final MarketData marketData;
    private final SymbolCatalog symbols;
    private final ConcurrentHashMap<String, CachedQuote> cache = new ConcurrentHashMap<String, CachedQuote>();

    public QuoteService(MarketData marketData, SymbolCatalog symbols) {
        this.marketData = marketData;
        this.symbols = symbols;
    }

    public QuoteView quote(String rawSymbol) {
        Symbol symbol = symbols.requireMarketSymbol(rawSymbol);
        long now = System.currentTimeMillis();
        QuoteSnapshot live = LiveMarketHub.get().quote(symbol.name());
        if (live != null && now - live.getTs() < 60_000L) {
            return toBody(live);
        }
        CachedQuote cached = cache.get(symbol.name());
        if (cached != null && now - cached.storedAt < CACHE_MS) {
            return toBody(cached.quote);
        }
        try {
            QuoteSnapshot quote = marketData.getQuote(symbol);
            cache.put(symbol.name(), new CachedQuote(quote, now));
            return toBody(quote);
        } catch (RuntimeException e) {
            if (cached != null) {
                return toBody(cached.quote.withStale(true));
            }
            throw e;
        }
    }

    public QuoteView toBody(QuoteSnapshot quote) {
        QuoteView body = new QuoteView();
        body.setSymbol(quote.getSymbol());
        body.setSource(quote.getSource());
        body.setLast(quote.getLast());
        body.setOpen(quote.getOpen());
        body.setHigh(quote.getHigh());
        body.setLow(quote.getLow());
        body.setPrevClose(quote.getPrevClose());
        if (quote.getPrevClose() != null && !DecimalUtils.isZero(quote.getPrevClose())) {
            BigDecimal change = DecimalUtils.subtract(quote.getLast(), quote.getPrevClose());
            body.setChange(change);
            body.setChangePct(DecimalUtils.percent(change, quote.getPrevClose()));
        }
        body.setTs(quote.getTs());
        body.setStale(quote.isStale());
        return body;
    }

    private static final class CachedQuote {
        private final QuoteSnapshot quote;
        private final long storedAt;

        private CachedQuote(QuoteSnapshot quote, long storedAt) {
            this.quote = quote;
            this.storedAt = storedAt;
        }
    }
}
