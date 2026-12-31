package com.gantenx.nethuns.source.binance.restful;

import static com.gantenx.nethuns.utils.FutureUtils.NO_OP_CONSUMER;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.converter.CandleConverter;
import com.gantenx.nethuns.converter.OrderListResponse;
import com.gantenx.nethuns.source.binance.model.AccountInfo;
import com.gantenx.nethuns.source.binance.model.OrderResponse;
import com.gantenx.nethuns.source.binance.model.TickerPrice;
import com.gantenx.nethuns.utils.FutureUtils;
import com.gantenx.nethuns.utils.RetrofitUtils;
import retrofit2.Call;


public class BinanceService {

    private static final int MAX_DAY_LIMIT = 1500;
    private static final int MAX_KLINE_LIMIT = 1000;
    private static final int MAX_KLINE_PAGES = 50;

    private static final QuoteApi quoteApi = RetrofitClient.getMarketRetrofit().create(QuoteApi.class);
    private static final QuoteApi tradeApi = RetrofitClient.getRetrofitInstance().create(QuoteApi.class);

    public static List<Candle> getKline(String symbol, Period period, long startTime, long endTime) {
        if (DateUtils.getDaysBetween(startTime, endTime) > MAX_DAY_LIMIT) {
            throw new RuntimeException("Kline time too long!");
        }
        List<Candle> candles = new ArrayList<Candle>();
        long cursor = startTime;
        for (int page = 0; page < MAX_KLINE_PAGES && cursor <= endTime; page++) {
            Call<List<List<Object>>> call =
                    quoteApi.getKline(symbol, period.getDesc(), cursor, endTime, MAX_KLINE_LIMIT);
            List<Candle> batch = FutureUtils.get(RetrofitUtils.enqueueRequest(call, CandleConverter::kline, NO_OP_CONSUMER));
            if (batch == null || batch.isEmpty()) {
                break;
            }
            for (Candle candle : batch) {
                if (candles.isEmpty() || candle.getTimestamp() > candles.get(candles.size() - 1).getTimestamp()) {
                    candles.add(candle);
                }
            }
            Candle last = batch.get(batch.size() - 1);
            if (batch.size() < MAX_KLINE_LIMIT || last.getTimestamp() < cursor) {
                break;
            }
            cursor = last.getTimestamp() + 1L;
        }
        return candles;
    }

    public static BigDecimal getLastPrice(String symbol) {
        TickerPrice ticker = FutureUtils.get(quoteApi.getTickerPrice(symbol));
        if (ticker == null || ticker.getPrice() == null) {
            throw new IllegalStateException("Binance ticker price missing for " + symbol);
        }
        return DecimalUtils.of(ticker.getPrice());
    }

    public static TickerPrice getTicker24hr(String symbol) {
        TickerPrice ticker = FutureUtils.get(quoteApi.getTicker24hr(symbol));
        if (ticker == null || ticker.getLastPrice() == null) {
            throw new IllegalStateException("Binance 24hr ticker missing for " + symbol);
        }
        return ticker;
    }

    public static List<OrderListResponse> getOrderList() {
        return FutureUtils.get(tradeApi.getOrder());
    }

    public static OrderResponse orderTest() {
        return FutureUtils.get(tradeApi.orderTest("BTCUSDT", "BUY", "MARKET"));
    }

    public static AccountInfo getAccountInfo() {
        return FutureUtils.get(tradeApi.getAccount());
    }
}
