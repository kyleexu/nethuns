package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.gantenx.nethuns.config.ReportProperties;

class ReportCatalogTest {

    @TempDir
    Path tempDir;

    @Test
    void listsAndLoadsJsonReports() throws Exception {
        Path report = tempDir.resolve("2026-12-30").resolve("18:49")
                .resolve("rsi_strategy_result_chart_QQQUSD_f0a962cb-4dc1-48.json");
        Files.createDirectories(report.getParent());
        Files.write(report, ("{\"symbol\":\"QQQUSD\",\"startDate\":\"20240102\",\"endDate\":\"20241001\","
                + "\"summary\":{\"initialBalance\":10000,\"finalBalance\":10579,\"returnPct\":5.79,"
                + "\"orderCount\":6,\"tradeCount\":3},\"indicators\":[]}").getBytes(StandardCharsets.UTF_8));

        ReportCatalog catalog = catalogFor(tempDir);
        List<ReportSummary> reports = catalog.list();
        assertEquals(1, reports.size());
        Map<String, Object> payload = catalog.load(reports.get(0).getId());
        assertEquals("QQQUSD", payload.get("symbol"));
    }

    @Test
    void listsAndLoadsHtmlReports() throws Exception {
        Path report = tempDir.resolve("2026-12-30").resolve("18:49")
                .resolve("rsi_strategy_result_chart_QQQUSD_f0a962cb-4dc1-48.html");
        Files.createDirectories(report.getParent());
        Files.write(report, sampleHtml().getBytes(StandardCharsets.UTF_8));

        ReportCatalog catalog = catalogFor(tempDir);
        List<ReportSummary> reports = catalog.list();
        assertEquals(1, reports.size());
        assertEquals("QQQUSD", reports.get(0).getSymbol());
        assertEquals("20240102", reports.get(0).getStartDate());
        assertEquals(5.79, reports.get(0).getReturnPct(), 0.001);

        Map<String, Object> payload = catalog.load(reports.get(0).getId());
        assertEquals("QQQUSD", payload.get("symbol"));
    }

    @Test
    void deletesBothExportedFiles() throws Exception {
        Files.write(tempDir.resolve("demo.json"), "{\"symbol\":\"QQQUSD\"}".getBytes(StandardCharsets.UTF_8));
        Files.write(tempDir.resolve("demo.html"), sampleHtml().getBytes(StandardCharsets.UTF_8));
        ReportCatalog catalog = catalogFor(tempDir);
        String id = catalog.list().get(0).getId();
        catalog.delete(id);
        assertTrue(catalog.list().isEmpty());
        assertTrue(!Files.exists(tempDir.resolve("demo.html")));
        assertThrows(ReportNotFoundException.class, () -> catalog.delete(id));
        assertThrows(IllegalArgumentException.class, () -> catalog.delete(ReportIds.encode("../x")));
    }

    @Test
    void rejectsPathTraversalId() {
        ReportCatalog catalog = catalogFor(tempDir);
        String evil = ReportIds.encode("../secret");
        assertThrows(IllegalArgumentException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                catalog.load(evil);
            }
        });
    }

    @Test
    void missingReportIsNotFound() {
        ReportCatalog catalog = catalogFor(tempDir);
        assertThrows(ReportNotFoundException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                catalog.load(ReportIds.encode("missing/report"));
            }
        });
    }

    @Test
    void invalidIdIsRejected() {
        ReportCatalog catalog = catalogFor(tempDir);
        assertThrows(IllegalArgumentException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                catalog.load("%%%");
            }
        });
        assertTrue(catalog.list().isEmpty());
    }

    private ReportCatalog catalogFor(Path root) {
        ReportProperties properties = new ReportProperties();
        properties.setExportDir(root.toString());
        return new ReportCatalog(properties);
    }

    private static String sampleHtml() {
        return "<html><script>const REPORT = {\"symbol\":\"QQQUSD\",\"startDate\":\"20240102\","
                + "\"endDate\":\"20241001\",\"summary\":{\"initialBalance\":10000,\"finalBalance\":10579,"
                + "\"returnPct\":5.79,\"orderCount\":6,\"tradeCount\":3}};</script></html>";
    }
}
