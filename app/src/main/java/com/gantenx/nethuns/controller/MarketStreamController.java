package com.gantenx.nethuns.controller;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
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

@RestController
@RequestMapping("/api")
public class MarketStreamController {

    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "market-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    private final QuoteService quotes;

    public MarketStreamController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("symbol") String rawSymbol,
            @RequestParam(value = "period", required = false, defaultValue = "1d") String rawPeriod) {
        Symbol symbol = Symbol.valueOf(rawSymbol.trim().toUpperCase());
        Period period = Period.fromDesc(rawPeriod);
        SseEmitter emitter = new SseEmitter(0L);
        LiveMarketHub.Listener listener = new LiveMarketHub.Listener() {
            @Override
            public void onQuote(QuoteSnapshot quote) {
                if (symbol.name().equals(quote.getSymbol())) {
                    send(emitter, "quote", quotes.toBody(quote));
                }
            }

            @Override
            public void onCandle(String candleSymbol, String candlePeriod, Candle candle) {
                if (symbol.name().equals(candleSymbol) && period.getDesc().equals(candlePeriod)) {
                    send(emitter, "kline", candleBody(symbol.name(), period.getDesc(), candle));
                }
            }
        };
        LiveMarketHub.get().addListener(listener);
        MarketStreamSupervisor.get().watchKline(symbol, period);
        ScheduledFuture<?> heartbeat = HEARTBEAT.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    emitter.send(SseEmitter.event().comment("keepalive"));
                } catch (Exception e) {
                    emitter.complete();
                }
            }
        }, 15, 15, TimeUnit.SECONDS);
        AtomicBoolean cleaned = new AtomicBoolean(false);
        Runnable cleanup = new Runnable() {
            @Override
            public void run() {
                if (!cleaned.compareAndSet(false, true)) {
                    return;
                }
                heartbeat.cancel(false);
                LiveMarketHub.get().removeListener(listener);
                MarketStreamSupervisor.get().unwatchKline(symbol, period);
            }
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("quote").data(quotes.quote(symbol.name())));
            QuoteSnapshot live = LiveMarketHub.get().quote(symbol.name());
            if (live != null) {
                emitter.send(SseEmitter.event().name("quote").data(quotes.toBody(live)));
            }
            Candle liveCandle = LiveMarketHub.get().candle(symbol.name(), period.getDesc());
            if (liveCandle != null) {
                emitter.send(SseEmitter.event().name("kline")
                        .data(candleBody(symbol.name(), period.getDesc(), liveCandle)));
            }
        } catch (Exception e) {
            cleanup.run();
            emitter.completeWithError(e);
        }
        return emitter;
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

    private static void send(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException e) {
            emitter.complete();
        }
    }
}
