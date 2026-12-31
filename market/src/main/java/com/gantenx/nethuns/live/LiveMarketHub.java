package com.gantenx.nethuns.live;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.model.Candle;

public final class LiveMarketHub {

    public interface Listener {
        void onQuote(QuoteSnapshot quote);

        void onCandle(String symbol, String period, Candle candle);
    }

    private static final LiveMarketHub INSTANCE = new LiveMarketHub();

    private final ConcurrentHashMap<String, QuoteSnapshot> quotes = new ConcurrentHashMap<String, QuoteSnapshot>();
    private final ConcurrentHashMap<String, Candle> candles = new ConcurrentHashMap<String, Candle>();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();

    private LiveMarketHub() {}

    public static LiveMarketHub get() {
        return INSTANCE;
    }

    public QuoteSnapshot quote(String symbol) {
        return symbol == null ? null : quotes.get(symbol);
    }

    public Candle candle(String symbol, String period) {
        return candles.get(key(symbol, period));
    }

    public void publishQuote(QuoteSnapshot quote) {
        if (quote == null || quote.getSymbol() == null) {
            return;
        }
        quotes.put(quote.getSymbol(), quote);
        for (Listener listener : listeners) {
            try {
                listener.onQuote(quote);
            } catch (RuntimeException e) {
                // One broken subscriber must not take down the upstream feed.
                listeners.remove(listener);
            }
        }
    }

    public void publishCandle(String symbol, String period, Candle candle) {
        if (symbol == null || period == null || candle == null) {
            return;
        }
        candles.put(key(symbol, period), candle);
        for (Listener listener : listeners) {
            try {
                listener.onCandle(symbol, period, candle);
            } catch (RuntimeException e) {
                listeners.remove(listener);
            }
        }
    }

    public void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public List<QuoteSnapshot> quotes() {
        return new ArrayList<QuoteSnapshot>(quotes.values());
    }

    private static String key(String symbol, String period) {
        return symbol + "|" + period;
    }
}
