package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.ReportProperties;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.paper.PaperSessionRepository;

class JdbcReportRepositoryTest {

    private static final long NOW = 1_798_680_000_000L;

    @TempDir
    Path tempDir;

    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void openDatabase() throws Exception {
        ReportProperties properties = new ReportProperties();
        properties.setDbPath(tempDir.resolve("nethuns.db").toString());
        properties.getPostgres().setUrl(env("NETHUNS_TEST_DB_URL"));
        properties.getPostgres().setUsername(env("NETHUNS_TEST_DB_USER"));
        properties.getPostgres().setPassword(env("NETHUNS_TEST_DB_PASSWORD"));
        dataSource = new DatabaseConfig().dataSource(properties);
        jdbc = new JdbcTemplate(dataSource);
        clean();
    }

    @AfterEach
    void closeDatabase() throws Exception {
        clean();
        if (dataSource instanceof AutoCloseable) {
            ((AutoCloseable) dataSource).close();
        }
    }

    @Test
    void storesAndLoadsReportPayload() {
        JdbcReportRepository repository = new JdbcReportRepository(jdbc);

        ReportSummary summary = new ReportSummary();
        summary.setId("abc");
        summary.setFileName("demo.json");
        summary.setRelativePath("demo.json");
        summary.setSymbol("QQQUSD");
        summary.setStrategy("均线交叉");
        summary.setStrategyId("s1");
        summary.setPeriod("1d");
        summary.setStartDate("20240102");
        summary.setEndDate("20241001");
        summary.setInitialBalance(10000d);
        summary.setFinalBalance(10579d);
        summary.setReturnPct(5.79);
        summary.setBuyHoldReturnPct(19.5);
        summary.setTradeCount(3);
        summary.setOrderCount(6);
        summary.setExportedAt("2026-12-30 18:49");
        summary.setModifiedAt(NOW);
        Map<String, Object> order = new java.util.LinkedHashMap<String, Object>();
        order.put("t", 1L);
        order.put("date", "20240102");
        order.put("side", "BUY");
        order.put("price", 10.5);
        order.put("quantity", 2d);
        repository.save(summary, null,
                "{\"symbol\":\"QQQUSD\",\"summary\":{\"returnPct\":5.79},\"orders\":[{\"t\":1,\"date\":\"20240102\",\"side\":\"BUY\",\"price\":10.5,\"quantity\":2}]}",
                java.util.Collections.singletonList(order), java.util.Collections.<Map<String, Object>>emptyList());

        assertEquals(1, repository.list().size());
        assertEquals(NOW, repository.list().get(0).getModifiedAt());
        assertEquals("均线交叉", repository.find("abc").getStrategy());
        assertEquals("s1", repository.find("abc").getStrategyId());
        assertEquals("1d", repository.list().get(0).getPeriod());
        assertNull(repository.find("missing"));
        assertEquals(19.5, repository.find("abc").getBuyHoldReturnPct());
        Map<String, Object> payload = repository.load("abc");
        assertEquals("QQQUSD", payload.get("symbol"));
        assertEquals(1, ((List<?>) payload.get("orders")).size());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE report_id = 'abc'", Integer.class));

        ReportSummary other = new ReportSummary();
        other.setId("def");
        other.setFileName("other.json");
        other.setRelativePath("other.json");
        other.setModifiedAt(NOW);
        Map<String, Object> otherOrder = new java.util.LinkedHashMap<String, Object>();
        otherOrder.put("t", 2L);
        otherOrder.put("date", "20240103");
        otherOrder.put("side", "SELL");
        otherOrder.put("price", 20d);
        otherOrder.put("quantity", 1d);
        repository.save(other, null,
                "{\"symbol\":\"BTCUSDT\",\"orders\":[{\"t\":2,\"date\":\"20240103\",\"side\":\"SELL\",\"price\":20,\"quantity\":1}]}",
                java.util.Collections.singletonList(otherOrder), java.util.Collections.<Map<String, Object>>emptyList());
        assertEquals("SELL", ((Map<?, ?>) ((List<?>) repository.load("def").get("orders")).get(0)).get("side"));
        assertEquals("BUY", ((Map<?, ?>) ((List<?>) repository.load("abc").get("orders")).get(0)).get("side"));
        repository.delete("def");

        summary.setSymbol("BTCUSDT");
        summary.setReturnPct(null);
        summary.setTradeCount(null);
        repository.save(summary, null, "{\"symbol\":\"BTCUSDT\"}",
                java.util.Collections.<Map<String, Object>>emptyList(),
                java.util.Collections.<Map<String, Object>>emptyList());
        assertEquals(1, repository.list().size());
        assertNull(repository.list().get(0).getReturnPct());
        assertNull(repository.list().get(0).getTradeCount());
        assertEquals("BTCUSDT", repository.load("abc").get("symbol"));
        repository.delete("abc");
        assertNull(repository.find("abc"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE report_id = 'abc'", Integer.class));
    }

    @Test
    void overwritesPaperSnapshot() {
        PaperSessionRepository repository = new PaperSessionRepository(jdbc);
        List<Order> orders = Collections.singletonList(new Order(1L, Symbol.QQQUSD, Side.BUY, 436.78, 2.5, NOW));
        List<Order> otherOrders = Collections.singletonList(new Order(1L, Symbol.QQQUSD, Side.SELL, 440.0, 1.0, NOW));
        List<Position> positions = Collections.singletonList(new Position(Symbol.QQQUSD, 1L, 436.78, 2.5, 0.1, NOW));
        repository.saveSnapshot("p1", "RUNNING", Symbol.QQQUSD, "s1", "1d", 60, 10000, 0, 436.78, NOW, NOW, 10000, "us-default",
                "美股默认", "RATE", 0.001, 50, orders, positions);
        repository.saveSnapshot("p1", "RUNNING", Symbol.QQQUSD, "s1", "1h", 60, 9000.5, 2.5, 436.78, NOW, NOW, 10000,
                "us-default", "美股默认", "RATE", 0.001, 25, orders, positions);
        repository.saveSnapshot("p2", "RUNNING", Symbol.QQQUSD, "s2", "1d", 60, 8000, 1, 436.78, NOW, NOW, 20000, "us-default",
                "美股默认", "RATE", 0.001, 100, otherOrders, positions);
        repository.markStopped();

        Map<String, Object> session = repository.load("p1");
        assertEquals("STOPPED", session.get("status"));
        assertEquals("s1", session.get("strategyId"));
        assertEquals("1h", session.get("period"));
        assertEquals(2, repository.list().size());
        assertNull(session.get("strategyName"));
        assertEquals(9000.5, session.get("balance"));
        assertEquals(25.0, session.get("addPct"));
        assertEquals(NOW, session.get("lastTimestamp"));
        assertEquals(1, ((List<?>) session.get("orders")).size());
        assertEquals("BUY", ((Map<?, ?>) ((List<?>) session.get("orders")).get(0)).get("side"));
        assertEquals("SELL", ((Map<?, ?>) ((List<?>) repository.load("p2").get("orders")).get(0)).get("side"));
        assertEquals(1, ((List<?>) session.get("positions")).size());
    }

    private void clean() {
        jdbc.update("DELETE FROM backtest_trade");
        jdbc.update("DELETE FROM backtest_order");
        jdbc.update("DELETE FROM report");
        jdbc.update("DELETE FROM paper_session");
        jdbc.update("DELETE FROM paper_order");
        jdbc.update("DELETE FROM paper_position");
    }

    private static String env(String key) {
        String value = System.getenv(key);
        return value == null ? "" : value;
    }
}
