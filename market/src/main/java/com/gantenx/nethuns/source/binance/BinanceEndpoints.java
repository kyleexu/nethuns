package com.gantenx.nethuns.source.binance;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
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
 * 选择当前网络可达的 Binance 公开行情入口。主站走原来的 api.binance.com /
 * stream.binance.com；配置了代理时经代理探测。主站不可达时改用官方行情镜像。
 */
@Slf4j
public final class BinanceEndpoints {

    private static final OkHttpClient HTTP = newHttpClient(3, 3, 4);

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

    public static OkHttpClient newHttpClient(long connectSeconds, long readSeconds, long callSeconds) {
        OkHttpClient.Builder builder = new OkHttpClient.Builder();
        if (connectSeconds > 0) {
            builder.connectTimeout(connectSeconds, TimeUnit.SECONDS);
        }
        if (readSeconds > 0) {
            builder.readTimeout(readSeconds, TimeUnit.SECONDS);
        }
        if (callSeconds > 0) {
            builder.callTimeout(callSeconds, TimeUnit.SECONDS);
        }
        applyProxy(builder);
        return builder.build();
    }

    public static OkHttpClient.Builder applyProxy(OkHttpClient.Builder builder) {
        Proxy proxy = proxy();
        if (proxy != null) {
            builder.proxy(proxy);
            InetSocketAddress address = (InetSocketAddress) proxy.address();
            log.info("Binance HTTP client using proxy {}:{}", address.getHostString(), address.getPort());
        }
        return builder;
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
            if (proxy() != null) {
                return pingHttps(host, port);
            }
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

    private static boolean pingHttps(String host, int port) {
        Request request = new Request.Builder().url("https://" + host + ":" + port + "/").get().build();
        try (Response response = HTTP.newCall(request).execute()) {
            return response != null;
        } catch (IOException e) {
            return false;
        }
    }

    static Proxy proxy() {
        String proxyHost = System.getProperty("https.proxyHost");
        String proxyPort = System.getProperty("https.proxyPort");
        if (proxyHost != null && !proxyHost.trim().isEmpty()) {
            int port = parsePort(proxyPort, 443);
            return new Proxy(Proxy.Type.HTTP, new InetSocketAddress(proxyHost.trim(), port));
        }
        String raw = firstNonEmpty(env("HTTPS_PROXY"), env("https_proxy"), env("HTTP_PROXY"), env("http_proxy"));
        if (raw == null) {
            return null;
        }
        try {
            URI uri = URI.create(raw.contains("://") ? raw : "http://" + raw);
            String host = uri.getHost();
            if (host == null || host.isEmpty()) {
                return null;
            }
            int port = uri.getPort() > 0 ? uri.getPort() : 80;
            return new Proxy(Proxy.Type.HTTP, new InetSocketAddress(host, port));
        } catch (Exception e) {
            log.warn("Ignore invalid Binance proxy URL {}", raw);
            return null;
        }
    }

    private static int parsePort(String value, int fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String env(String key) {
        String value = System.getenv(key);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String firstNonEmpty(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return null;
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
