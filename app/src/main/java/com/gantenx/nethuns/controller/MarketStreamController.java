package com.gantenx.nethuns.controller;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.market.QuoteService;
import com.gantenx.nethuns.symbol.SymbolCatalog;

@RestController
@RequestMapping("/api")
public class MarketStreamController {

    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "market-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    private static final int MAX_PENDING = 200;
    private static final Executor[] SENDERS = newSenders(4);

    private static Executor[] newSenders(int count) {
        Executor[] senders = new Executor[count];
        for (int i = 0; i < count; i++) {
            final String name = "market-sse-sender-" + i;
            senders[i] = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, name);
                thread.setDaemon(true);
                return thread;
            });
        }
        return senders;
    }

    private final QuoteService quotes;
    private final SymbolCatalog symbols;

    public MarketStreamController(QuoteService quotes, SymbolCatalog symbols) {
        this.quotes = quotes;
        this.symbols = symbols;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("symbol") String rawSymbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String rawPeriod) {
        Symbol symbol = symbols.requireMarketSymbol(rawSymbol);
        Period period = symbols.requirePeriod(rawSymbol, rawPeriod);
        // Resolve the first quote before opening the stream so failures surface as normal HTTP errors.
        Map<String, Object> initial = quotes.quote(symbol.name());
        final Stream stream = new Stream(symbol, period);
        stream.open(initial);
        return stream.emitter;
    }

    /** One browser connection. Sends run off the upstream socket thread and stop at the first failure. */
    private final class Stream implements LiveMarketHub.Listener {
        private final Symbol symbol;
        private final Period period;
        private final SseEmitter emitter = new SseEmitter(0L);
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final AtomicInteger pending = new AtomicInteger();
        private final Executor sender = SENDERS[Math.floorMod(System.identityHashCode(this), SENDERS.length)];
        private final AtomicBoolean watched = new AtomicBoolean(true);
        private volatile ScheduledFuture<?> heartbeat;

        private Stream(Symbol symbol, Period period) {
            this.symbol = symbol;
            this.period = period;
        }

        private void open(Map<String, Object> initial) {
            Runnable cleanup = new Runnable() {
                @Override
                public void run() {
                    close();
                }
            };
            emitter.onCompletion(cleanup);
            emitter.onTimeout(cleanup);
            emitter.onError(error -> close());
            MarketStreamSupervisor.get().watchKline(symbol, period);
            heartbeat = HEARTBEAT.scheduleAtFixedRate(new Runnable() {
                @Override
                public void run() {
                    send(SseEmitter.event().comment("keepalive"));
                }
            }, 15, 15, TimeUnit.SECONDS);
            send(SseEmitter.event().name("quote").data(initial));
            Candle liveCandle = LiveMarketHub.get().candle(symbol.name(), period.getDesc());
            if (liveCandle != null) {
                send(SseEmitter.event().name("kline").data(candleBody(symbol.name(), period.getDesc(), liveCandle)));
            }
            LiveMarketHub.get().addListener(this);
            if (closed.get()) {
                release();
            }
        }

        @Override
        public void onQuote(QuoteSnapshot quote) {
            if (symbol.name().equals(quote.getSymbol())) {
                enqueue("quote", quotes.toBody(quote));
            }
        }

        @Override
        public void onCandle(String candleSymbol, String candlePeriod, Candle candle) {
            if (symbol.name().equals(candleSymbol) && period.getDesc().equals(candlePeriod)) {
                enqueue("kline", candleBody(candleSymbol, candlePeriod, candle));
            }
        }

        private void enqueue(final String name, final Object data) {
            if (closed.get() || pending.get() > MAX_PENDING) {
                return;
            }
            pending.incrementAndGet();
            sender.execute(new Runnable() {
                @Override
                public void run() {
                    pending.decrementAndGet();
                    send(SseEmitter.event().name(name).data(data));
                }
            });
        }

        private void send(SseEmitter.SseEventBuilder event) {
            if (closed.get()) {
                return;
            }
            try {
                emitter.send(event);
            } catch (IOException | RuntimeException e) {
                // The container completes the response after a failed write; completing it here corrupts it.
                close();
            }
        }

        private void close() {
            if (closed.compareAndSet(false, true)) {
                release();
            }
        }

        private void release() {
            ScheduledFuture<?> task = heartbeat;
            if (task != null) {
                task.cancel(false);
            }
            LiveMarketHub.get().removeListener(this);
            if (watched.compareAndSet(true, false)) {
                MarketStreamSupervisor.get().unwatchKline(symbol, period);
            }
        }
    }

    private static Map<String, Object> candleBody(String symbol, String period, Candle candle) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("symbol", symbol);
        row.put("period", period);
        row.put("t", candle.getTimestamp());
        row.put("date", DateUtils.getDate(candle.getTimestamp()));
        row.put("open", candle.getOpen());
        row.put("high", candle.getHigh());
        row.put("low", candle.getLow());
        row.put("close", candle.getClose());
        row.put("volume", candle.getVolume());
        return row;
    }
}
