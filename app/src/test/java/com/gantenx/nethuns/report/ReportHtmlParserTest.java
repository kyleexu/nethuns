package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportHtmlParserTest {

    @Test
    void extractsEmbeddedReportJson() {
        String html = "<script>const REPORT = {\"symbol\":\"QQQUSD\",\"summary\":{\"returnPct\":5.79},"
                + "\"note\":\"brace } inside string\"};</script>";
        Map<String, Object> payload = ReportHtmlParser.parse(html);
        assertEquals("QQQUSD", payload.get("symbol"));
        assertTrue(payload.get("summary") instanceof Map);
    }

    @Test
    void rejectsMissingPayload() {
        assertThrows(IllegalArgumentException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                ReportHtmlParser.parse("<html></html>");
            }
        });
    }

    @Test
    void reportIdRoundTrip() {
        String path = "2026-12-30/18:49/rsi_strategy_result_chart_QQQUSD_f0a962cb-4dc1-48";
        assertEquals(path, ReportIds.decode(ReportIds.encode(path)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void parseKeepsOrders() {
        String html = "const REPORT = {\"orders\":[{\"side\":\"BUY\"}]};";
        Map<String, Object> payload = ReportHtmlParser.parse(html);
        List<Map<String, Object>> orders = (List<Map<String, Object>>) payload.get("orders");
        assertEquals("BUY", orders.get(0).get("side"));
    }
}
