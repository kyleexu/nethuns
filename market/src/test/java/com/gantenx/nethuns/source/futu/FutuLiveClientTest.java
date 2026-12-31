package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.From;
import com.gantenx.nethuns.commons.enums.Symbol;

class FutuLiveClientTest {

    @Test
    void quoteSubscriptionsStayWithinFutuQuota() {
        int futuSymbols = 0;
        for (Symbol symbol : Symbol.values()) {
            if (symbol.getFrom() == From.FUTU) {
                futuSymbols++;
            }
        }
        assertTrue(futuSymbols > 0);
        assertTrue(FutuLiveClient.subscriptionCount(0) <= 100);
        assertTrue(FutuLiveClient.subscriptionCount(6) <= 100);
    }
}
