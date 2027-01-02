package com.gantenx.nethuns.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

class LiveMarketParserTest {

    @BeforeEach
    void loadListedSymbols() {
        SymbolRegistry.replaceAll(Arrays.asList(
                new Symbol("QQQ", "QQQ", "USD", "FUTU"),
                new Symbol("700.HK", "700.HK", "HKD", "FUTU"),
                new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE")));
    }

    @Test
    void parsesBinanceTickerAndKline() {
        QuoteSnapshot quote = LiveMarketParser.binanceTicker(
                "{\"stream\":\"btcusdt@ticker\",\"data\":{\"e\":\"24hrTicker\",\"E\":10,\"s\":\"BTCUSDT\","
                        + "\"c\":\"101.5\",\"o\":\"100\",\"h\":\"102\",\"l\":\"99\",\"x\":\"98.5\"}}");
        assertNotNull(quote);
        assertEquals("BTCUSDT", quote.getSymbol());
        assertEquals("BINANCE", quote.getSource());
        assertEquals(0, DecimalUtils.of("101.5").compareTo(quote.getLast()));
        assertEquals(0, DecimalUtils.of("98.5").compareTo(quote.getPrevClose()));

        LiveMarketParser.CandleEvent candle = LiveMarketParser.binanceKline(
                "{\"data\":{\"e\":\"kline\",\"s\":\"BTCUSDT\",\"k\":{\"t\":20,\"s\":\"BTCUSDT\",\"i\":\"1m\","
                        + "\"o\":\"1\",\"h\":\"2\",\"l\":\"0.5\",\"c\":\"1.5\",\"v\":\"9\"}}}");
        assertNotNull(candle);
        assertEquals("BTCUSDT", candle.getSymbol());
        assertEquals("1m", candle.getPeriod());
        assertEquals(0, DecimalUtils.of("1.5").compareTo(candle.getCandle().getClose()));
        assertEquals(false, candle.isClosed());

        LiveMarketParser.CandleEvent closed = LiveMarketParser.binanceKline(
                "{\"data\":{\"e\":\"kline\",\"s\":\"BTCUSDT\",\"k\":{\"t\":20,\"s\":\"BTCUSDT\",\"i\":\"1m\","
                        + "\"o\":\"1\",\"h\":\"2\",\"l\":\"0.5\",\"c\":\"1.5\",\"v\":\"9\",\"x\":true}}}");
        assertNotNull(closed);
        assertEquals(true, closed.isClosed());
    }

    @Test
    void parsesFutuQuoteAndDailyKline() {
        QuoteSnapshot quote = LiveMarketParser.futuQuote(
                "{\"type\":\"QUOTE\",\"symbol\":\"US.QQQ\",\"data\":{\"data_time_ms\":11,\"last_price\":400.2,"
                        + "\"open_price\":399,\"high_price\":401,\"low_price\":398,\"prev_close_price\":397.5}}");
        assertNotNull(quote);
        assertEquals("QQQ", quote.getSymbol());
        assertEquals(0, DecimalUtils.of("400.2").compareTo(quote.getLast()));

        LiveMarketParser.CandleEvent candle = LiveMarketParser.futuKline(
                "{\"type\":\"KLINE\",\"symbol\":\"US.QQQ\",\"data\":{\"period\":\"1D\",\"kl_list\":[{"
                        + "\"time_ms\":1704153600000,\"open_price\":1,\"high_price\":2,\"low_price\":0.5,"
                        + "\"close_price\":1.2,\"volume\":10}]}}");
        assertNotNull(candle);
        assertEquals("1d", candle.getPeriod());
        assertEquals(DateUtils.getTimestamp("20240102"), candle.getCandle().getTimestamp());
        assertEquals(0, DecimalUtils.of("1.2").compareTo(candle.getCandle().getClose()));
        assertEquals(false, candle.isClosed());

        QuoteSnapshot hk = LiveMarketParser.futuQuote(
                "{\"type\":\"QUOTE\",\"symbol\":\"HK.00700\",\"data\":{\"data_time_ms\":12,\"last_price\":380.4,"
                        + "\"open_price\":378,\"high_price\":382,\"low_price\":377,\"prev_close_price\":376.8}}");
        assertNotNull(hk);
        assertEquals("700.HK", hk.getSymbol());
        assertEquals(0, DecimalUtils.of("380.4").compareTo(hk.getLast()));
    }
}
