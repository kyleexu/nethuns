package com.gantenx.nethuns.engine.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

class ReportPayloadBuilderTest {

    @Test
    @SuppressWarnings("unchecked")
    void summaryIncludesWinRateHoldDaysAndBuyHold() {
        long t1 = 1_704_067_200_000L;
        long t2 = t1 + 86_400_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 100, 1000));
        klines.put(t2, new Candle(t2, 110, 120, 100, 120, 1200));

        Trade trade = new Trade();
        trade.setBuyTime(t1);
        trade.setSellTime(t2);
        trade.setBuyPrice(100);
        trade.setSellPrice(110);
        trade.setQuantity(1);
        trade.setProfit(10);
        trade.setProfitRate(0.1);
        trade.setHoldDays(1);

        TradeRecord record = new TradeRecord();
        record.setInitialBalance(10000);
        record.setBalance(10010);
        record.setFeeCount(1);
        record.setOrders(Collections.singletonList(new Order(1, Symbol.QQQUSD, Side.BUY, 100, 1, t1)));
        record.setRecords(Collections.singletonList(trade));

        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("rsiBuy", 30.0);
        params.put("rsiSell", 70.0);
        Map<String, Object> meta = new LinkedHashMap<String, Object>();
        meta.put("strategy", "RSI");
        meta.put("period", "1d");
        meta.put("params", params);

        Map<Long, Double> rsi = new LinkedHashMap<Long, Double>();
        rsi.put(t1, 28.5);
        rsi.put(t2, 41.0);

        Map<String, Object> payload = ReportPayloadBuilder.build(Symbol.QQQUSD, klines, record,
                Collections.singletonMap("RSI", rsi), meta);
        Map<String, Object> summary = (Map<String, Object>) payload.get("summary");
        assertEquals(1, summary.get("winCount"));
        assertEquals(100.0, ((Number) summary.get("winRate")).doubleValue(), 0.001);
        assertEquals(20.0, ((Number) summary.get("buyHoldReturnPct")).doubleValue(), 0.001);
        Map<String, Object> exportedTrade = ((java.util.List<Map<String, Object>>) payload.get("trades")).get(0);
        assertEquals(1L, ((Number) exportedTrade.get("holdDays")).longValue());
        assertEquals("RSI", payload.get("strategy"));
        assertEquals("1d", payload.get("period"));
        assertEquals(30.0, ((Number) ((Map<?, ?>) payload.get("params")).get("rsiBuy")).doubleValue(), 0.001);
        assertEquals(1, ((java.util.List<?>) payload.get("indicators")).size());
        java.util.List<?> equity = (java.util.List<?>) payload.get("equity");
        java.util.List<?> buyHoldEquity = (java.util.List<?>) payload.get("buyHoldEquity");
        assertEquals(2, equity.size());
        assertEquals(2, buyHoldEquity.size());
        assertEquals(12000.0, ((Number) ((Map<?, ?>) buyHoldEquity.get(1)).get("v")).doubleValue(), 0.001);
        assertTrue(((Number) summary.get("maxDrawdownPct")).doubleValue() >= 0.0);
    }
}
