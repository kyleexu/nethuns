package com.gantenx.nethuns.market;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.MarketData;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.live.LiveMarketHub;

@Service
public class QuoteService {

    private static final long CACHE_MS = 1000L;

    private final MarketData marketData;
    private final ConcurrentHashMap<String, CachedQuote> cache = new ConcurrentHashMap<String, CachedQuote>();

    public QuoteService(MarketData marketData) {
        this.marketData = marketData;
    }

    public Map<String, Object> quote(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.trim().isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        Symbol symbol = Symbol.valueOf(rawSymbol.trim().toUpperCase());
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

    public Map<String, Object> toBody(QuoteSnapshot quote) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("symbol", quote.getSymbol());
        body.put("source", quote.getSource());
        body.put("last", quote.getLast());
        body.put("open", quote.getOpen());
        body.put("high", quote.getHigh());
        body.put("low", quote.getLow());
        body.put("prevClose", quote.getPrevClose());
        Double change = null;
        Double changePct = null;
        if (quote.getPrevClose() != null && quote.getPrevClose() != 0) {
            change = quote.getLast() - quote.getPrevClose();
            changePct = change / quote.getPrevClose() * 100.0;
        }
        body.put("change", change);
        body.put("changePct", changePct);
        body.put("ts", quote.getTs());
        body.put("stale", quote.isStale());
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
