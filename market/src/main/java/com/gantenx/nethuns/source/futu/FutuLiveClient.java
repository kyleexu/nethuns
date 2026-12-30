package com.gantenx.nethuns.source.futu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

    private volatile boolean authenticated;
    private volatile long lastRefreshAt;
    private volatile WebSocket current;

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
            webSocket.send(subscribeFrame());
            log.info("Futu live quote authenticated");
            return;
        }
        if (root.has("ret_code") && root.get("ret_code").getAsInt() != 0) {
            log.warn("Futu live quote error: {}", text);
            return;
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
        current = null;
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

    private static String subscribeFrame() {
        List<String> quotes = new ArrayList<String>();
        List<Map<String, String>> klines = new ArrayList<Map<String, String>>();
        String adjust = FutuConfig.getAutype() == 0 ? "none" : "forward_exclude_dividend";
        for (Symbol symbol : Symbol.values()) {
            if (symbol.getFrom() != From.FUTU) {
                continue;
            }
            quotes.add(symbol.getPath());
            for (Period period : Period.values()) {
                if (period == Period.CSV) {
                    continue;
                }
                Map<String, String> item = new LinkedHashMap<String, String>();
                item.put("symbol", symbol.getPath());
                item.put("period", LiveMarketParser.futuPeriod(period));
                item.put("adjust", adjust);
                klines.add(item);
            }
        }
        Map<String, Object> frame = new LinkedHashMap<String, Object>();
        frame.put("id", "sub-live");
        frame.put("action", "subscribe");
        frame.put("quote", quotes);
        frame.put("kline", klines);
        return GSON.toJson(frame);
    }

    private static JsonObject parse(String text) {
        try {
            return new JsonParser().parse(text).getAsJsonObject();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
