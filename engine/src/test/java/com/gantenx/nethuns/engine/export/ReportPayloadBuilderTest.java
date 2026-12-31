package com.gantenx.nethuns.engine.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

class ReportPayloadBuilderTest {

    @Test
    void buildIncludesCandlesOrdersSummaryAndIndicators() {
        long t1 = 1_704_067_200_000L;
        long t2 = t1 + 86_400_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        klines.put(t2, new Candle(t2, 105, 120, 101, 118, 1200));

        TradeRecord record = new TradeRecord();
        record.setInitialBalance(10000);
        record.setBalance(10100);
        record.setFeeCount(10);
        record.setOrders(Collections.singletonList(new Order(1, Symbol.QQQUSD, Side.BUY, 105, 1.5, t1)));
        record.setRecords(Collections.emptyList());

        Map<Long, Double> rsi = new LinkedHashMap<Long, Double>();
        rsi.put(t1, 28.5);
        rsi.put(t2, 41.0);

        Map<String, Object> payload = ReportPayloadBuilder.build(Symbol.QQQUSD, klines, record,
                Collections.singletonMap("RSI", rsi), null);
        assertEquals("QQQUSD", payload.get("symbol"));
        assertEquals("BUY", ((Map<?, ?>) ((java.util.List<?>) payload.get("orders")).get(0)).get("side"));
        Map<?, ?> summary = (Map<?, ?>) payload.get("summary");
        assertTrue(summary.containsKey("winRate"));
        assertTrue(summary.containsKey("buyHoldReturnPct"));
        assertTrue(summary.containsKey("maxDrawdownPct"));
        assertFalse(((java.util.List<?>) payload.get("equity")).isEmpty());
        assertFalse(((java.util.List<?>) payload.get("buyHoldEquity")).isEmpty());
        assertEquals("RSI", ((Map<?, ?>) ((java.util.List<?>) payload.get("indicators")).get(0)).get("name"));
    }

    @Test
    void chartHelpersRebuildCandlesAndEquity() {
        long t1 = 1_704_067_200_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        List<Map<String, Object>> candles = ReportPayloadBuilder.candleRows(klines);
        assertEquals(1, candles.size());
        assertEquals(105.0, candles.get(0).get("close"));
        assertTrue(ReportPayloadBuilder.indicatorRows(Collections.<String, Map<Long, Double>>emptyMap()).isEmpty());
        assertFalse(ReportPayloadBuilder.buyHoldEquityRows(klines, 10000).isEmpty());
        assertFalse(ReportPayloadBuilder
                .equityRows(Symbol.QQQUSD, klines, Collections.<Order>emptyList(), 10000).isEmpty());
    }
}
