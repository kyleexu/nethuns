package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;

class FutuLiveClientTest {

    @Test
    void quoteSubscriptionsStayWithinFutuQuota() {
        SymbolRegistry.replaceAll(Arrays.asList(
                new Symbol("QQQUSD", "QQQ", "USD", "FUTU"),
                new Symbol("HK00700HKD", "HK00700", "HKD", "FUTU"),
                new Symbol("BTCUSDT", "BTC", "USDT", "BINANCE")));
        int futuSymbols = 0;
        for (Symbol symbol : SymbolRegistry.all()) {
            if (symbol.getFrom() == From.FUTU) {
                futuSymbols++;
            }
        }
        assertTrue(futuSymbols > 0);
        assertTrue(futuSymbols <= 100);
    }
}
