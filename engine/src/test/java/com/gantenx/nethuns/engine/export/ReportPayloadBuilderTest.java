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
import com.gantenx.nethuns.commons.model.ChartCandle;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.Summary;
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

        List<Long> timestamps = new java.util.ArrayList<Long>(klines.keySet());
        Summary summary = ReportPayloadBuilder.buildSummary(Symbol.QQQUSD, klines, timestamps, record);
        List<ReportOrder> orders = ReportPayloadBuilder.orderRows(record);
        List<IndicatorSeries> indicators = ReportPayloadBuilder
                .indicatorRows(Collections.singletonMap("RSI", rsi));

        assertEquals(1, orders.size());
        assertEquals("BUY", orders.get(0).getSide());
        assertEquals(10000.0, summary.getInitialBalance());
        assertEquals(10100.0, summary.getFinalBalance());
        assertEquals(0.0, summary.getWinRate());
        assertTrue(summary.getBuyHoldReturnPct() > 0.0);
        assertTrue(summary.getMaxDrawdownPct() >= 0.0);
        assertFalse(ReportPayloadBuilder.equityRows(Symbol.QQQUSD, klines, record.getOrders(), 10000).isEmpty());
        assertFalse(ReportPayloadBuilder.buyHoldEquityRows(klines, 10000).isEmpty());
        assertEquals("RSI", indicators.get(0).getName());
    }

    @Test
    void chartHelpersRebuildCandlesAndEquity() {
        long t1 = 1_704_067_200_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        List<ChartCandle> candles = ReportPayloadBuilder.candleRows(klines);
        assertEquals(1, candles.size());
        assertEquals(105.0, candles.get(0).getClose());
        assertTrue(ReportPayloadBuilder.indicatorRows(Collections.<String, Map<Long, Double>>emptyMap()).isEmpty());
        assertFalse(ReportPayloadBuilder.buyHoldEquityRows(klines, 10000).isEmpty());
        assertFalse(ReportPayloadBuilder
                .equityRows(Symbol.QQQUSD, klines, Collections.<Order>emptyList(), 10000).isEmpty());
    }
}
