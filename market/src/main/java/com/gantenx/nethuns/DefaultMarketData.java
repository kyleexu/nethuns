package com.gantenx.nethuns;

import static com.gantenx.nethuns.commons.enums.From.CSV;
import static com.gantenx.nethuns.commons.enums.From.FUTU;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.source.binance.model.TickerPrice;
import com.gantenx.nethuns.source.binance.restful.BinanceService;
import com.gantenx.nethuns.source.futu.FutuService;
import com.gantenx.nethuns.source.futu.FutuSnapshotResponse;

public class DefaultMarketData implements MarketData {

    @Override
    public Map<Long, Candle> getKLineMap(Symbol symbol, Period period, long startTime, long endTime) {
        return CandleService.getKLineMap(symbol, period, startTime, endTime);
    }

    @Override
    public double getLastPrice(Symbol symbol) {
        return getQuote(symbol).getLast();
    }

    @Override
    public QuoteSnapshot getQuote(Symbol symbol) {
        if (FUTU.equals(symbol.getFrom())) {
            return futuQuote(symbol);
        }
        if (CSV.equals(symbol.getFrom())) {
            return candleQuote(symbol, true);
        }
        return binanceQuote(symbol);
    }

    private static QuoteSnapshot futuQuote(Symbol symbol) {
        FutuSnapshotResponse.Snapshot snapshot = FutuService.getSnapshot(symbol.getPath());
        if (snapshot != null && snapshot.getLastPrice() != null && snapshot.getLastPrice() > 0) {
            return new QuoteSnapshot(symbol.name(), symbol.getFrom().name(), snapshot.getLastPrice(),
                    snapshot.getOpenPrice(), snapshot.getHighPrice(), snapshot.getLowPrice(),
                    snapshot.getPrevClosePrice(), System.currentTimeMillis(), false);
        }
        return candleQuote(symbol, true);
    }

    private static QuoteSnapshot binanceQuote(Symbol symbol) {
        try {
            TickerPrice ticker = BinanceService.getTicker24hr(symbol.getPath());
            double last = Double.parseDouble(ticker.getLastPrice());
            return new QuoteSnapshot(symbol.name(), symbol.getFrom().name(), last, parse(ticker.getOpenPrice()),
                    parse(ticker.getHighPrice()), parse(ticker.getLowPrice()), parse(ticker.getPrevClosePrice()),
                    System.currentTimeMillis(), false);
        } catch (RuntimeException e) {
            return candleQuote(symbol, true);
        }
    }

    private static QuoteSnapshot candleQuote(Symbol symbol, boolean stale) {
        long end = System.currentTimeMillis();
        long start = end - 15L * 24 * 3600 * 1000;
        Period period = CSV.equals(symbol.getFrom()) ? Period.CSV : Period.D_1;
        Map<Long, Candle> klineMap = CandleService.getKLineMap(symbol, period, start, end);
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalStateException("No quote available for " + symbol);
        }
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        timestamps.sort(Long::compareTo);
        Candle lastBar = klineMap.get(timestamps.get(timestamps.size() - 1));
        Candle prevBar = timestamps.size() > 1 ? klineMap.get(timestamps.get(timestamps.size() - 2)) : null;
        return new QuoteSnapshot(symbol.name(), symbol.getFrom().name(), lastBar.getClose(), lastBar.getOpen(),
                lastBar.getHigh(), lastBar.getLow(), prevBar == null ? null : prevBar.getClose(), lastBar.getTimestamp(),
                stale);
    }

    private static Double parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        return Double.parseDouble(raw);
    }
}
