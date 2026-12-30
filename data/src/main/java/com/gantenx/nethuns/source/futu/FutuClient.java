package com.gantenx.nethuns.source.futu;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

@Slf4j
public class FutuClient {

    private static final Gson GSON = new Gson();
    private static final OkHttpClient HTTP = new OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS).build();

    public FutuKlineResponse getHistoryKline(String symbol, Map<String, String> query) {
        String path = "/api/v1.0/quote/" + symbol + "/history-kline";
        return get(path, query, FutuKlineResponse.class);
    }

    public <T> T get(String path, Map<String, String> query, Class<T> type) {
        FutuConfig.requireCredentials();
        IOException lastIo = null;
        RuntimeException lastBiz = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                String body = executeGet(path, query);
                T parsed = GSON.fromJson(body, type);
                if (parsed instanceof FutuKlineResponse) {
                    FutuKlineResponse kline = (FutuKlineResponse) parsed;
                    Integer retCode = kline.getRetCode();
                    if (retCode != null && retCode == -11 && attempt < 3) {
                        sleepQuietly(1000L * attempt);
                        continue;
                    }
                    if (retCode == null || retCode != 0) {
                        throw new IllegalStateException(
                                "Futu history kline failed: " + kline.getRetCode() + " " + kline.getRetMsg());
                    }
                }
                return parsed;
            } catch (IOException e) {
                lastIo = e;
                sleepQuietly(500L * attempt);
            } catch (RuntimeException e) {
                lastBiz = e;
                if (attempt == 3) {
                    throw e;
                }
                sleepQuietly(500L * attempt);
            }
        }
        if (lastBiz != null) {
            throw lastBiz;
        }
        throw new IllegalStateException("Futu request failed: " + path, lastIo);
    }

    private String executeGet(String path, Map<String, String> query) throws IOException {
        HttpUrl url = buildUrl(path, query);
        String queryString = url.encodedQuery() == null ? "" : url.encodedQuery();
        String timestampMs = serverTimeMs();
        String signPlain = FutuSigner.buildSignPlain(timestampMs, "GET", path, queryString, "");
        String signature = FutuSigner.sign(signPlain, FutuConfig.getPrivateKeyFile());

        Request request = new Request.Builder().url(url).get().header("Accept", "application/json")
                .header("Content-Type", "application/json").header("X-Api-Key", FutuConfig.getAppKey())
                .header("X-Timestamp", timestampMs).header("X-Nonce", UUID.randomUUID().toString().replace("-", ""))
                .header("Authorization", signature).build();

        try (Response response = HTTP.newCall(request).execute()) {
            ResponseBody body = response.body();
            String text = body == null ? "" : body.string();
            if (!response.isSuccessful()) {
                throw new IOException("Futu HTTP " + response.code() + ": " + text);
            }
            return text;
        }
    }

    private HttpUrl buildUrl(String path, Map<String, String> query) {
        HttpUrl base = HttpUrl.parse(FutuConfig.getHost() + path);
        if (base == null) {
            throw new IllegalArgumentException("Invalid Futu URL: " + FutuConfig.getHost() + path);
        }
        HttpUrl.Builder builder = base.newBuilder();
        if (query != null) {
            for (Map.Entry<String, String> entry : query.entrySet()) {
                if (entry.getValue() != null) {
                    builder.addQueryParameter(entry.getKey(), entry.getValue());
                }
            }
        }
        return builder.build();
    }

    private String serverTimeMs() {
        HttpUrl url = HttpUrl.parse(FutuConfig.getHost() + "/api/v1.0/server-time");
        Request request = new Request.Builder().url(url).get().header("Accept", "application/json").build();
        try (Response response = HTTP.newCall(request).execute()) {
            ResponseBody body = response.body();
            if (response.isSuccessful() && body != null) {
                FutuServerTimeResponse parsed = GSON.fromJson(body.string(), FutuServerTimeResponse.class);
                if (parsed != null && parsed.getServerTimeMs() != null) {
                    return String.valueOf(parsed.getServerTimeMs());
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch Futu server time, falling back to local clock: {}", e.getMessage());
        }
        return String.valueOf(System.currentTimeMillis());
    }

    public static Map<String, String> newQuery() {
        return new LinkedHashMap<>();
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
