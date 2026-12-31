package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.ReportProperties;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.paper.PaperSession;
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
        summary.setInitialBalance(DecimalUtils.of(10000));
        summary.setFinalBalance(DecimalUtils.of(10579));
        summary.setReturnPct(DecimalUtils.of("5.79"));
        summary.setBuyHoldReturnPct(DecimalUtils.of("19.5"));
        summary.setTradeCount(3);
        summary.setOrderCount(6);
        summary.setExportedAt("2026-12-30 18:49");
        summary.setModifiedAt(NOW);
        ReportOrder order = new ReportOrder();
        order.setT(1L);
        order.setDate("20240102");
        order.setSide("BUY");
        order.setPrice(DecimalUtils.of("10.5"));
        order.setQuantity(DecimalUtils.of(2));
        repository.save(summary, null,
                "{\"symbol\":\"QQQUSD\",\"summary\":{\"returnPct\":5.79},\"orders\":[{\"t\":1,\"date\":\"20240102\",\"side\":\"BUY\",\"price\":10.5,\"quantity\":2}]}",
                Collections.singletonList(order), Collections.<ReportTrade>emptyList());

        assertEquals(1, repository.list().size());
        assertEquals(NOW, repository.list().get(0).getModifiedAt());
        assertEquals("均线交叉", repository.find("abc").getStrategy());
        assertEquals("s1", repository.find("abc").getStrategyId());
        assertEquals("1d", repository.list().get(0).getPeriod());
        assertNull(repository.find("missing"));
        assertTrue(DecimalUtils.eq(DecimalUtils.of("19.5"), repository.find("abc").getBuyHoldReturnPct()));
        BacktestReport payload = repository.load("abc");
        assertEquals("QQQUSD", payload.getSymbol());
        assertEquals(1, payload.getOrders().size());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE report_id = 'abc'", Integer.class));

        ReportSummary other = new ReportSummary();
        other.setId("def");
        other.setFileName("other.json");
        other.setRelativePath("other.json");
        other.setModifiedAt(NOW);
        ReportOrder otherOrder = new ReportOrder();
        otherOrder.setT(2L);
        otherOrder.setDate("20240103");
        otherOrder.setSide("SELL");
        otherOrder.setPrice(DecimalUtils.of(20));
        otherOrder.setQuantity(DecimalUtils.of(1));
        repository.save(other, null,
                "{\"symbol\":\"BTCUSDT\",\"orders\":[{\"t\":2,\"date\":\"20240103\",\"side\":\"SELL\",\"price\":20,\"quantity\":1}]}",
                Collections.singletonList(otherOrder), Collections.<ReportTrade>emptyList());
        assertEquals("SELL", repository.load("def").getOrders().get(0).getSide());
        assertEquals("BUY", repository.load("abc").getOrders().get(0).getSide());
        repository.delete("def");

        summary.setSymbol("BTCUSDT");
        summary.setReturnPct(null);
        summary.setTradeCount(null);
        repository.save(summary, null, "{\"symbol\":\"BTCUSDT\"}",
                Collections.<ReportOrder>emptyList(), Collections.<ReportTrade>emptyList());
        assertEquals(1, repository.list().size());
        assertNull(repository.list().get(0).getReturnPct());
        assertNull(repository.list().get(0).getTradeCount());
        assertEquals("BTCUSDT", repository.load("abc").getSymbol());
        repository.delete("abc");
        assertNull(repository.find("abc"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE report_id = 'abc'", Integer.class));
    }

    @Test
    void overwritesPaperSnapshot() {
        PaperSessionRepository repository = new PaperSessionRepository(jdbc);
        List<Order> orders = Collections.singletonList(
                new Order(1L, Symbol.QQQUSD, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW));
        List<Order> otherOrders = Collections.singletonList(
                new Order(1L, Symbol.QQQUSD, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW));
        List<Position> positions = Collections.singletonList(
                new Position(Symbol.QQQUSD, 1L, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), DecimalUtils.of("0.1"), NOW));
        repository.saveSnapshot("p1", "RUNNING", Symbol.QQQUSD, "s1", "1d", 60, DecimalUtils.of(10000), DecimalUtils.ZERO,
                DecimalUtils.of("436.78"), NOW, NOW, DecimalUtils.of(10000), "us-default", "美股默认", "RATE", DecimalUtils.of("0.001"),
                DecimalUtils.of(50), orders, positions);
        repository.saveSnapshot("p1", "RUNNING", Symbol.QQQUSD, "s1", "1h", 60, DecimalUtils.of("9000.5"), DecimalUtils.of("2.5"),
                DecimalUtils.of("436.78"), NOW, NOW, DecimalUtils.of(10000), "us-default", "美股默认", "RATE", DecimalUtils.of("0.001"),
                DecimalUtils.of(25), orders, positions);
        repository.saveSnapshot("p2", "RUNNING", Symbol.QQQUSD, "s2", "1d", 60, DecimalUtils.of(8000), DecimalUtils.ONE,
                DecimalUtils.of("436.78"), NOW, NOW, DecimalUtils.of(20000), "us-default", "美股默认", "RATE", DecimalUtils.of("0.001"),
                DecimalUtils.of(100), otherOrders, positions);
        assertNull(repository.load("p1").getEndedAt());
        repository.markStopped();

        PaperSession session = repository.load("p1");
        assertEquals("STOPPED", session.getStatus());
        assertNotNull(session.getEndedAt());
        assertEquals("s1", session.getStrategyId());
        assertEquals("1h", session.getPeriod());
        assertEquals(2, repository.list().size());
        assertNull(session.getStrategyName());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("9000.5"), session.getBalance()));
        assertTrue(DecimalUtils.eq(DecimalUtils.of(25), session.getAddPct()));
        assertEquals(NOW, session.getLastTimestamp());
        assertEquals(1, session.getOrders().size());
        assertEquals("BUY", session.getOrders().get(0).getSide());
        assertEquals("SELL", repository.load("p2").getOrders().get(0).getSide());
        assertEquals(1, session.getPositions().size());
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
