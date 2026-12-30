package com.gantenx.nethuns.source.binance;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import com.gantenx.nethuns.commons.constant.Constants;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 选择当前网络可达的 Binance 公开行情入口。主站超时时改用官方行情镜像。
 */
@Slf4j
public final class BinanceEndpoints {

    private static final OkHttpClient HTTP = new OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS).callTimeout(4, TimeUnit.SECONDS).build();

    private static volatile String restBase;
    private static volatile String streamBase;

    private BinanceEndpoints() {}

    public static String restBase() {
        if (restBase == null) {
            synchronized (BinanceEndpoints.class) {
                if (restBase == null) {
                    restBase = resolveRest();
                }
            }
        }
        return restBase;
    }

    public static String streamBase() {
        if (streamBase == null) {
            synchronized (BinanceEndpoints.class) {
                if (streamBase == null) {
                    streamBase = resolveStream();
                }
            }
        }
        return streamBase;
    }

    static List<String> restCandidates() {
        List<String> urls = new ArrayList<String>();
        addUnique(urls, env("BINANCE_MARKET_URL"));
        addUnique(urls, Constants.BINANCE_URL);
        addUnique(urls, "https://data-api.binance.vision");
        addUnique(urls, "https://api.binance.me");
        return urls;
    }

    static List<String> streamCandidates() {
        List<String> urls = new ArrayList<String>();
        addUnique(urls, env("BINANCE_STREAM_URL"));
        addUnique(urls, "wss://stream.binance.com:9443/stream");
        addUnique(urls, "wss://data-stream.binance.vision/stream");
        addUnique(urls, "wss://stream.binance.me:9443/stream");
        return urls;
    }

    private static String resolveRest() {
        for (String candidate : restCandidates()) {
            if (pingRest(candidate)) {
                log.info("Using Binance REST market endpoint {}", candidate);
                return trimSlash(candidate);
            }
            log.warn("Binance REST market endpoint unreachable: {}", candidate);
        }
        log.warn("No Binance REST market endpoint reachable, falling back to {}", Constants.BINANCE_URL);
        return Constants.BINANCE_URL;
    }

    private static String resolveStream() {
        for (String candidate : streamCandidates()) {
            if (pingStream(candidate)) {
                log.info("Using Binance WebSocket market endpoint {}", candidate);
                return trimSlash(candidate);
            }
            log.warn("Binance WebSocket market endpoint unreachable: {}", candidate);
        }
        log.warn("No Binance WebSocket market endpoint reachable, falling back to data-stream.binance.vision");
        return "wss://data-stream.binance.vision/stream";
    }

    private static boolean pingRest(String base) {
        Request request = new Request.Builder().url(trimSlash(base) + "/api/v3/ping").get().build();
        try (Response response = HTTP.newCall(request).execute()) {
            return response.isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean pingStream(String base) {
        try {
            URI uri = URI.create(base);
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : 443;
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(host, port), 3000);
                return true;
            } finally {
                socket.close();
            }
        } catch (Exception e) {
            return false;
        }
    }

    private static String env(String key) {
        String value = System.getenv(key);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static void addUnique(List<String> urls, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        String normalized = trimSlash(value);
        if (!urls.contains(normalized)) {
            urls.add(normalized);
        }
    }

    private static String trimSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
