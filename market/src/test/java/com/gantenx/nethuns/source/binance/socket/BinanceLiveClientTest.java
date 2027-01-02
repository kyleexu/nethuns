package com.gantenx.nethuns.source.binance.socket;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;

class BinanceLiveClientTest {

    @Test
    void streamsFollowTheCurrentRegistry() {
        SymbolRegistry.replaceAll(Arrays.asList(
                new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE"),
                new Symbol("QQQUSD", "QQQ", "USD", "FUTU")));
        String before = BinanceLiveClient.streams();
        assertTrue(before.contains("btcusdt@ticker"));
        assertFalse(before.contains("ethusdt@ticker"));

        SymbolRegistry.replaceAll(Arrays.asList(
                new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE"),
                new Symbol("ETHUSDT", "ETH", "USDT", "BINANCE"),
                new Symbol("QQQUSD", "QQQ", "USD", "FUTU")));
        String after = BinanceLiveClient.streams();
        assertTrue(after.contains("btcusdt@ticker"));
        assertTrue(after.contains("ethusdt@ticker"));
        assertTrue(after.contains("ethusdt@kline_1m"));
    }
}
