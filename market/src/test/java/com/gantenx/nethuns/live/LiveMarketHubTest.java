package com.gantenx.nethuns.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.model.Candle;

class LiveMarketHubTest {

    @Test
    void dropsFailingListenerAndKeepsDelivering() {
        final AtomicInteger failures = new AtomicInteger();
        final AtomicInteger delivered = new AtomicInteger();
        LiveMarketHub.Listener broken = listener(failures, true);
        LiveMarketHub.Listener healthy = listener(delivered, false);
        LiveMarketHub hub = LiveMarketHub.get();
        hub.addListener(broken);
        hub.addListener(healthy);
        try {
            QuoteSnapshot quote = new QuoteSnapshot("TESTHUB", "FUTU", 1, 1.0, 1.0, 1.0, 1.0, 1L, false);
            hub.publishQuote(quote);
            hub.publishQuote(quote);
            assertEquals(1, failures.get());
            assertEquals(2, delivered.get());
        } finally {
            hub.removeListener(broken);
            hub.removeListener(healthy);
        }
    }

    private static LiveMarketHub.Listener listener(final AtomicInteger count, final boolean fail) {
        return new LiveMarketHub.Listener() {
            @Override
            public void onQuote(QuoteSnapshot quote) {
                count.incrementAndGet();
                if (fail) {
                    throw new IllegalStateException("ResponseBodyEmitter has already completed");
                }
            }

            @Override
            public void onCandle(String symbol, String period, Candle candle) {}
        };
    }
}
