package com.gantenx.nethuns.commons.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;

class StockSymbolsTest {

    @Test
    void normalizesUsAndHongKongDisplayCodes() {
        assertEquals("TSLA", StockSymbols.normalizeUsSymbol("TSLAUSD"));
        assertEquals("700.HK", StockSymbols.normalizeHongKongSymbol("700.HK"));
        assertEquals("005.HK", StockSymbols.normalizeHongKongSymbol("HK00005HKD"));
        assertEquals("9988.HK", StockSymbols.normalizeHongKongSymbol("HK09988HKD"));
    }

    @Test
    void mapsFutuHongKongPaths() {
        assertEquals("HK.00700", StockSymbols.futuHongKongPath("700.HK"));
        assertEquals("HK.00005", StockSymbols.futuHongKongPath("005.HK"));
    }

    @Test
    void detectsLegacyRowsForMigration() {
        assertEquals("NVDA", StockSymbols.canonicalFutuSymbol("NVDAUSD", "FUTU"));
        assertEquals("700.HK", StockSymbols.canonicalFutuSymbol("HK00700HKD", "FUTU"));
        assertNull(StockSymbols.canonicalFutuSymbol("700.HK", "FUTU"));
        assertNull(StockSymbols.canonicalFutuSymbol("TSLA", "FUTU"));
        assertNull(StockSymbols.canonicalFutuSymbol("BTCUSDT", "BINANCE"));
    }

    @Test
    void symbolPathUsesNewCodes() {
        Symbol us = new Symbol("TSLA", "TSLA", "USD", "FUTU");
        Symbol hk = new Symbol("700.HK", "700.HK", "HKD", "FUTU");
        Symbol coin = new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE");
        assertEquals("US.TSLA", us.getPath());
        assertEquals("HK.00700", hk.getPath());
        assertEquals("BTCUSDT", coin.getPath());
    }
}