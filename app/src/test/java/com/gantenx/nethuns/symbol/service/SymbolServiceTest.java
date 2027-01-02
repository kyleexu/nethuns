package com.gantenx.nethuns.symbol.service;

import com.gantenx.nethuns.symbol.model.ListedSymbol;
import com.gantenx.nethuns.symbol.model.SymbolWriteRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SymbolServiceTest {

    @Test
    void normalizeUsesDefaultPeriodsWhenMissing() {
        SymbolWriteRequest request = new SymbolWriteRequest();
        request.setSymbol("qqqusd");
        request.setBase("QQQ");
        request.setQuote("USD");
        request.setSource("FUTU");
        ListedSymbol row = SymbolService.normalize(request, null);
        assertEquals("QQQ", row.getSymbol());
        assertEquals("QQQ", row.getBase());
        assertEquals(SymbolCatalog.DEFAULT_PERIODS, row.getPeriods());
    }

    @Test
    void normalizeRejectsUnknownSource() {
        SymbolWriteRequest request = new SymbolWriteRequest();
        request.setSymbol("QQQ");
        request.setBase("QQQ");
        request.setQuote("USD");
        request.setSource("NYSE");
        request.setPeriods(Arrays.asList("1d"));
        assertThrows(IllegalArgumentException.class, () -> SymbolService.normalize(request, null));
    }
}