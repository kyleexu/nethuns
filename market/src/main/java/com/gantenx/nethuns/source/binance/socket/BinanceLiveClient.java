package com.gantenx.nethuns.source.binance.socket;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;
import com.gantenx.nethuns.live.LiveMarketHub;
import com.gantenx.nethuns.live.LiveMarketParser;
import com.gantenx.nethuns.live.ReconnectingSocket;
import com.gantenx.nethuns.source.binance.BinanceEndpoints;
import okhttp3.OkHttpClient;
import okhttp3.WebSocket;

public class BinanceLiveClient extends ReconnectingSocket {

    private static final OkHttpClient HTTP = proxiedClient();

    public BinanceLiveClient() {
        super("binance-live");
    }

    @Override
    protected OkHttpClient httpClient() {
        return HTTP;
    }

    private static OkHttpClient proxiedClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS);
        BinanceEndpoints.applyProxy(builder);
        return builder.build();
    }

    @Override
    protected String url() {
        return BinanceEndpoints.streamBase() + "?streams=" + streams();
    }

    @Override
    protected void onOpen(WebSocket webSocket) {
        // Combined stream URL already includes subscriptions.
    }

    @Override
    protected void onText(WebSocket webSocket, String text) {
        QuoteSnapshot quote = LiveMarketParser.binanceTicker(text);
        if (quote != null) {
            LiveMarketHub.get().publishQuote(quote);
            return;
        }
        LiveMarketParser.CandleEvent candle = LiveMarketParser.binanceKline(text);
        if (candle != null) {
            LiveMarketHub.get().publishCandle(candle.getSymbol(), candle.getPeriod(), candle.getCandle(),
                    candle.isClosed());
        }
    }

    static String streams() {
        List<String> parts = new ArrayList<String>();
        for (Symbol symbol : SymbolRegistry.all()) {
            if (symbol.getFrom() != From.BINANCE) {
                continue;
            }
            String path = symbol.getPath().toLowerCase();
            parts.add(path + "@ticker");
            for (Period period : Period.values()) {
                if (period == Period.CSV) {
                    continue;
                }
                parts.add(path + "@kline_" + period.getDesc());
            }
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                builder.append('/');
            }
            builder.append(parts.get(i));
        }
        return builder.toString();
    }
}
