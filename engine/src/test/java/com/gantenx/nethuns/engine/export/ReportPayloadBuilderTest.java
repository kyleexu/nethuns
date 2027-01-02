package com.gantenx.nethuns.engine.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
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
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.Summary;
import com.gantenx.nethuns.engine.model.TradeRecord;

class ReportPayloadBuilderTest {

    private static final Symbol QQQ = new Symbol("QQQUSD", "QQQ", "USD", "FUTU");

    @Test
    void buildIncludesCandlesOrdersSummaryAndIndicators() {
        long t1 = 1_704_067_200_000L;
        long t2 = t1 + 86_400_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        klines.put(t2, new Candle(t2, 105, 120, 101, 118, 1200));

        TradeRecord record = new TradeRecord();
        record.setInitialBalance(DecimalUtils.of(10000));
        record.setBalance(DecimalUtils.of(10100));
        record.setFeeCount(DecimalUtils.of(10));
        record.setOrders(Collections.singletonList(
                new Order(1, QQQ, Side.BUY, DecimalUtils.of(105), DecimalUtils.of("1.5"), t1)));
        record.setRecords(Collections.emptyList());

        Map<Long, BigDecimal> rsi = new LinkedHashMap<Long, BigDecimal>();
        rsi.put(t1, DecimalUtils.of("28.5"));
        rsi.put(t2, DecimalUtils.of(41));

        List<Long> timestamps = new java.util.ArrayList<Long>(klines.keySet());
        Summary summary = ReportPayloadBuilder.buildSummary(QQQ, klines, timestamps, record);
        List<ReportOrder> orders = ReportPayloadBuilder.orderRows(record);
        List<IndicatorSeries> indicators = ReportPayloadBuilder
                .indicatorRows(Collections.singletonMap("RSI", rsi));

        assertEquals(1, orders.size());
        assertEquals("BUY", orders.get(0).getSide());
        assertEquals(0, DecimalUtils.of(10000).compareTo(summary.getInitialBalance()));
        assertEquals(0, DecimalUtils.of(10100).compareTo(summary.getFinalBalance()));
        assertEquals(0, DecimalUtils.ZERO.compareTo(summary.getWinRate()));
        assertTrue(DecimalUtils.isPositive(summary.getBuyHoldReturnPct()));
        assertTrue(DecimalUtils.ge(summary.getMaxDrawdownPct(), DecimalUtils.ZERO));
        assertFalse(ReportPayloadBuilder.equityRows(QQQ, klines, record.getOrders(), DecimalUtils.of(10000))
                .isEmpty());
        assertFalse(ReportPayloadBuilder.buyHoldEquityRows(klines, DecimalUtils.of(10000)).isEmpty());
        assertEquals("RSI", indicators.get(0).getName());
    }

    @Test
    void chartHelpersRebuildCandlesAndEquity() {
        long t1 = 1_704_067_200_000L;
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        List<ChartCandle> candles = ReportPayloadBuilder.candleRows(klines);
        assertEquals(1, candles.size());
        assertEquals(0, DecimalUtils.of(105).compareTo(candles.get(0).getClose()));
        assertTrue(ReportPayloadBuilder.indicatorRows(Collections.<String, Map<Long, BigDecimal>>emptyMap()).isEmpty());
        assertFalse(ReportPayloadBuilder.buyHoldEquityRows(klines, DecimalUtils.of(10000)).isEmpty());
        assertFalse(ReportPayloadBuilder
                .equityRows(QQQ, klines, Collections.<Order>emptyList(), DecimalUtils.of(10000)).isEmpty());
    }
}
