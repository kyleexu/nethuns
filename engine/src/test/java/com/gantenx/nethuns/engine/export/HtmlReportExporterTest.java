package com.gantenx.nethuns.engine.export;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

class HtmlReportExporterTest {

    @Test
    void renderEmbedsCandlesOrdersAndRsiWithoutExternalAssets() throws Exception {
        long t1 = 1_704_067_200_000L;
        long t2 = t1 + 86_400_000L;
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        klines.put(t2, new Candle(t2, 105, 120, 101, 118, 1200));

        TradeRecord record = new TradeRecord();
        record.setInitialBalance(10000);
        record.setBalance(10100);
        record.setFeeCount(10);
        record.setOrders(Collections.singletonList(new Order(1, Symbol.QQQUSD, Side.BUY, 105, 1.5, t1)));
        record.setRecords(Collections.emptyList());

        Map<Long, Double> rsi = new LinkedHashMap<>();
        rsi.put(t1, 28.5);
        rsi.put(t2, 41.0);

        HtmlReportExporter exporter = new HtmlReportExporter("test_chart", true);
        String html = exporter.render(Symbol.QQQUSD, klines, record, Collections.singletonMap("RSI", rsi));

        assertTrue(html.contains("Nethuns 回测报告"));
        assertTrue(html.contains("\"symbol\":\"QQQUSD\""));
        assertTrue(html.contains("\"side\":\"BUY\""));
        assertTrue(html.contains("\"name\":\"RSI\""));
        assertTrue(html.contains("priceChart"));
        assertTrue(html.contains("\"winRate\":"));
        assertTrue(html.contains("\"buyHoldReturnPct\":"));
        assertTrue(html.contains("\"maxDrawdownPct\":"));
        assertTrue(html.contains("\"equity\":"));
        assertTrue(html.contains("\"buyHoldEquity\":"));
        assertFalse(html.contains("cdn."));
        assertFalse(html.contains("http://"));
        assertFalse(html.contains("https://"));
        assertFalse(html.contains("__REPORT_JSON__"));
    }

    @Test
    void renderOmitsIndicatorSeriesWhenNoneAreProvided() throws Exception {
        long t1 = 1_704_067_200_000L;
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(t1, new Candle(t1, 100, 110, 90, 105, 1000));
        TradeRecord record = new TradeRecord();
        record.setInitialBalance(10000);
        record.setBalance(10000);
        record.setFeeCount(0);
        record.setOrders(Collections.emptyList());
        record.setRecords(Collections.emptyList());

        HtmlReportExporter exporter = new HtmlReportExporter("test_chart", true);
        String json = exporter.toJson(Symbol.QQQUSD, klines, record, Collections.<String, Map<Long, Double>>emptyMap());
        assertTrue(json.contains("\"indicators\":[]"));
        assertFalse(json.contains("\"name\":\"RSI\""));
    }
}
