package com.gantenx.nethuns.engine.export;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

class HtmlReportExporterTest {

    @TempDir
    Path tempDir;

    @Test
    void exportWritesJsonWithCandlesOrdersAndRsi() throws Exception {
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

        String previous = System.getProperty("nethuns.export-dir");
        System.setProperty("nethuns.export-dir", tempDir.toString());
        try {
            HtmlReportExporter exporter = new HtmlReportExporter("test_chart", true);
            String fileId = exporter.export(Symbol.QQQUSD, klines, record, Collections.singletonMap("RSI", rsi), null);
            assertNotNull(fileId);

            Path jsonFile = findJson(tempDir);
            String json = new String(Files.readAllBytes(jsonFile), StandardCharsets.UTF_8);

            assertTrue(json.contains("\"symbol\":\"QQQUSD\""));
            assertTrue(json.contains("\"side\":\"BUY\""));
            assertTrue(json.contains("\"winRate\":"));
            assertTrue(json.contains("\"buyHoldReturnPct\":"));
            assertTrue(json.contains("\"maxDrawdownPct\":"));
            assertTrue(json.contains("\"equity\":"));
            assertTrue(json.contains("\"buyHoldEquity\":"));
            assertTrue(json.contains("\"name\":\"RSI\""));
            assertFalse(Files.exists(jsonFile.resolveSibling(jsonFile.getFileName().toString().replace(".json", ".html"))));
        } finally {
            if (previous == null) {
                System.clearProperty("nethuns.export-dir");
            } else {
                System.setProperty("nethuns.export-dir", previous);
            }
        }
    }

    @Test
    void jsonOmitsIndicatorSeriesWhenNoneAreProvided() throws Exception {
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
        String json = exporter.toJson(Symbol.QQQUSD, klines, record, Collections.<String, Map<Long, Double>>emptyMap(),
                null);
        assertTrue(json.contains("\"indicators\":[]"));
        assertFalse(json.contains("\"name\":\"RSI\""));
    }

    private static Path findJson(Path root) throws Exception {
        try (DirectoryStream<Path> days = Files.newDirectoryStream(root)) {
            for (Path day : days) {
                if (!Files.isDirectory(day)) {
                    continue;
                }
                try (DirectoryStream<Path> times = Files.newDirectoryStream(day)) {
                    for (Path time : times) {
                        if (!Files.isDirectory(time)) {
                            continue;
                        }
                        try (DirectoryStream<Path> files = Files.newDirectoryStream(time, "*.json")) {
                            for (Path file : files) {
                                return file;
                            }
                        }
                    }
                }
            }
        }
        throw new AssertionError("exported JSON report not found under " + root);
    }
}
