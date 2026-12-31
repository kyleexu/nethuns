package com.gantenx.nethuns.source.futu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import com.gantenx.nethuns.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.LiveMarketParser;
import com.gantenx.nethuns.live.ReconnectingSocket;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;
import okhttp3.WebSocket;

@Slf4j
public class FutuLiveClient extends ReconnectingSocket {

    private static final Gson GSON = new Gson();
    private static final long REFRESH_MS = 5L * 60L * 1000L;

    private static final long RETRY_SECONDS = 15L;
    private static final ScheduledExecutorService RETRY = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "futu-live-retry");
        thread.setDaemon(true);
        return thread;
    });

    private volatile boolean subscribed;
    private volatile boolean authenticated;
    private volatile long lastRefreshAt;
    private volatile WebSocket current;
    private final ConcurrentHashMap<String, Integer> klineWatchers = new ConcurrentHashMap<String, Integer>();

    public FutuLiveClient() {
        super("futu-live");
    }

    @Override
    protected String url() {
        return "wss://webapi-quote.futunn.com/ws";
    }

    @Override
    protected void onOpen(WebSocket webSocket) {
        current = webSocket;
        authenticated = false;
        subscribed = false;
        lastRefreshAt = 0L;
        try {
            FutuConfig.requireCredentials();
            webSocket.send(authFrame("auth"));
        } catch (RuntimeException e) {
            log.warn("Futu live quote skipped: {}", e.getMessage());
            webSocket.close(1000, "missing credentials");
        }
    }

    @Override
    protected void onText(WebSocket webSocket, String text) {
        maybeRefresh(webSocket);
        JsonObject root = parse(text);
        if (root == null) {
            return;
        }
        if (!authenticated && root.has("session_id")) {
            authenticated = true;
            lastRefreshAt = System.currentTimeMillis();
            String frame = subscribeFrame();
            webSocket.send(frame);
            log.info("Futu live quote authenticated, subscribing {} quotes and {} watched klines",
                    futuQuoteCount(), watchedKlineCount());
            return;
        }
        if (root.has("ret_code") && root.get("ret_code").getAsInt() != 0) {
            log.warn("Futu live quote error: {}", text);
            if (authenticated && !subscribed && text.contains("rate_limited")) {
                scheduleResubscribe(webSocket);
            }
            return;
        }
        if (!root.has("type") && root.has("ret_code") && root.get("ret_code").getAsInt() == 0 && root.has("data")
                && root.get("data").isJsonObject() && root.getAsJsonObject("data").has("id")) {
            String id = root.getAsJsonObject("data").get("id").getAsString();
            if ("sub-live".equals(id)) {
                subscribed = true;
            }
            log.info("Futu live quote ack: {}", id);
        }
        QuoteSnapshot quote = LiveMarketParser.futuQuote(text);
        if (quote != null) {
            LiveMarketHub.get().publishQuote(quote);
            return;
        }
        LiveMarketParser.CandleEvent candle = LiveMarketParser.futuKline(text);
        if (candle != null) {
            LiveMarketHub.get().publishCandle(candle.getSymbol(), candle.getPeriod(), candle.getCandle());
        }
    }

    @Override
    protected void onClosed() {
        authenticated = false;
        subscribed = false;
        current = null;
    }

    private void scheduleResubscribe(final WebSocket webSocket) {
        RETRY.schedule(new Runnable() {
            @Override
            public void run() {
                if (current == webSocket && authenticated && !subscribed) {
                    log.info("Futu live quote retrying subscription");
                    webSocket.send(subscribeFrame());
                }
            }
        }, RETRY_SECONDS, TimeUnit.SECONDS);
    }

    public void watchKline(Symbol symbol, Period period) {
        if (!isLiveKline(symbol, period)) {
            return;
        }
        String key = klineKey(symbol, period);
        final boolean[] first = new boolean[] {false};
        klineWatchers.compute(key, (ignored, previous) -> {
            if (previous == null) {
                first[0] = true;
                return Integer.valueOf(1);
            }
            return Integer.valueOf(previous.intValue() + 1);
        });
        if (first[0]) {
            sendKline("subscribe", symbol, period);
        }
    }

    public void unwatchKline(Symbol symbol, Period period) {
        if (!isLiveKline(symbol, period)) {
            return;
        }
        String key = klineKey(symbol, period);
        final boolean[] last = new boolean[] {false};
        klineWatchers.compute(key, (ignored, previous) -> {
            if (previous == null) {
                return null;
            }
            if (previous.intValue() <= 1) {
                last[0] = true;
                return null;
            }
            return Integer.valueOf(previous.intValue() - 1);
        });
        if (last[0]) {
            sendKline("unsubscribe", symbol, period);
        }
    }

    private void maybeRefresh(WebSocket webSocket) {
        if (!authenticated || System.currentTimeMillis() - lastRefreshAt < REFRESH_MS) {
            return;
        }
        webSocket.send(authFrame("refresh"));
        lastRefreshAt = System.currentTimeMillis();
    }

    private static String authFrame(String action) {
        long timestamp = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String signature = FutuSigner.sign(timestamp + "\n" + nonce + "\nWEBSOCKET\nws/auth",
                FutuConfig.getPrivateKeyFile());
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("auth_type", "appkey");
        data.put("credential_id", FutuConfig.getAppKey());
        data.put("authorization", signature);
        data.put("timestamp_ms", timestamp);
        data.put("nonce", nonce);
        Map<String, Object> frame = new LinkedHashMap<String, Object>();
        frame.put("id", action + "-" + timestamp);
        frame.put("action", action);
        frame.put("data", data);
        return GSON.toJson(frame);
    }

    private String subscribeFrame() {
        List<String> quotes = new ArrayList<String>();
        for (Symbol symbol : Symbol.values()) {
            if (symbol.getFrom() == From.FUTU) {
                quotes.add(symbol.getPath());
            }
        }
        Map<String, Object> frame = new LinkedHashMap<String, Object>();
        frame.put("id", "sub-live");
        frame.put("action", "subscribe");
        frame.put("quote", quotes);
        List<Map<String, String>> klines = watchedKlines();
        if (!klines.isEmpty()) {
            frame.put("kline", klines);
        }
        return GSON.toJson(frame);
    }

    private List<Map<String, String>> watchedKlines() {
        List<Map<String, String>> klines = new ArrayList<Map<String, String>>();
        for (String key : klineWatchers.keySet()) {
            String[] parts = key.split("\\|", 2);
            if (parts.length != 2) {
                continue;
            }
            try {
                klines.add(klineItem(Symbol.valueOf(parts[0]), Period.fromDesc(parts[1])));
            } catch (RuntimeException ignored) {
                // Drop stale keys if the catalog changes across a reconnect.
            }
        }
        return klines;
    }

    private void sendKline(String action, Symbol symbol, Period period) {
        WebSocket webSocket = current;
        if (!authenticated || webSocket == null) {
            return;
        }
        Map<String, Object> frame = new LinkedHashMap<String, Object>();
        frame.put("id", action + "-" + symbol.name() + "-" + period.getDesc());
        frame.put("action", action);
        List<Map<String, String>> klines = new ArrayList<Map<String, String>>();
        klines.add(klineItem(symbol, period));
        frame.put("kline", klines);
        webSocket.send(GSON.toJson(frame));
    }

    private static Map<String, String> klineItem(Symbol symbol, Period period) {
        Map<String, String> item = new LinkedHashMap<String, String>();
        item.put("symbol", symbol.getPath());
        item.put("period", LiveMarketParser.futuPeriod(period));
        item.put("adjust", FutuConfig.getAutype() == 0 ? "none" : "forward_exclude_dividend");
        return item;
    }

    private int futuQuoteCount() {
        int count = 0;
        for (Symbol symbol : Symbol.values()) {
            if (symbol.getFrom() == From.FUTU) {
                count++;
            }
        }
        return count;
    }

    private int watchedKlineCount() {
        return klineWatchers.size();
    }

    static int subscriptionCount(int watchedKlines) {
        int quotes = 0;
        for (Symbol symbol : Symbol.values()) {
            if (symbol.getFrom() == From.FUTU) {
                quotes++;
            }
        }
        return quotes + Math.max(watchedKlines, 0);
    }

    private static boolean isLiveKline(Symbol symbol, Period period) {
        return symbol != null && symbol.getFrom() == From.FUTU && period != null && period != Period.CSV;
    }

    private static String klineKey(Symbol symbol, Period period) {
        return symbol.name() + "|" + period.getDesc();
    }

    private static JsonObject parse(String text) {
        try {
            return new JsonParser().parse(text).getAsJsonObject();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
