package com.gantenx.nethuns.source.binance.restful;

import static com.gantenx.nethuns.commons.constant.Constants.BINANCE_URL;
import com.gantenx.nethuns.source.binance.BinanceEndpoints;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;


public class RetrofitClient {

    private static Retrofit retrofit;
    private static Retrofit marketRetrofit;
    private static OkHttpClient okHttpClient;
    private static OkHttpClient marketHttpClient;

    public static Retrofit getRetrofitInstance() {
        if (retrofit == null) {
            OkHttpClient.Builder builder = new OkHttpClient.Builder().addInterceptor(new AuthInterceptor());
            BinanceEndpoints.applyProxy(builder);
            okHttpClient = builder.build();

            retrofit = new Retrofit.Builder().baseUrl(withSlash(BINANCE_URL))
                    .addConverterFactory(GsonConverterFactory.create()).client(okHttpClient).build();
        }
        return retrofit;
    }

    public static Retrofit getMarketRetrofit() {
        if (marketRetrofit == null) {
            OkHttpClient.Builder builder = new OkHttpClient.Builder();
            BinanceEndpoints.applyProxy(builder);
            marketHttpClient = builder.build();
            marketRetrofit = new Retrofit.Builder().baseUrl(withSlash(BinanceEndpoints.restBase()))
                    .addConverterFactory(GsonConverterFactory.create()).client(marketHttpClient).build();
        }
        return marketRetrofit;
    }

    // 新增方法：关闭 OkHttp 的连接池
    public static void shutdown() {
        if (okHttpClient != null) {
            okHttpClient.dispatcher().executorService().shutdown();
            okHttpClient.connectionPool().evictAll();
        }
        if (marketHttpClient != null) {
            marketHttpClient.dispatcher().executorService().shutdown();
            marketHttpClient.connectionPool().evictAll();
        }
    }

    private static String withSlash(String url) {
        return url.endsWith("/") ? url : url + "/";
    }
}
