package com.gantenx.nethuns.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Collections;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.gantenx.nethuns.commons.enums.Side;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.config.DatabaseConfig;
import com.gantenx.nethuns.config.TestDatabase;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.paper.PaperSession;
import com.gantenx.nethuns.paper.PaperSessionRepository;

class JdbcReportRepositoryTest {

    private static final long NOW = 1_798_680_000_000L;
    private static final Symbol QQQ = new Symbol("QQQUSD", "QQQ", "USD", "FUTU");

    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void openDatabase() throws Exception {
        dataSource = new DatabaseConfig().dataSource(TestDatabase.properties());
        jdbc = new JdbcTemplate(dataSource);
        clean();
        jdbc.update("DELETE FROM strategy WHERE id IN ('s1','s2')");
        jdbc.update(
                "INSERT INTO strategy (id, name, spec_json, buy_pct, add_pct, sell_pct, max_position_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)",
                "s1", "均线交叉", "{\"indicators\":[],\"entry\":{},\"exit\":{}}", 100, 25, 100, 100, NOW, NOW);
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
        order.setFee(DecimalUtils.of("0.021"));
        repository.save(summary, Collections.singletonList(order), Collections.<ReportTrade>emptyList());

        assertEquals(NOW, repository.find("abc").getModifiedAt());
        assertEquals("均线交叉", repository.find("abc").getStrategy());
        assertEquals("s1", repository.find("abc").getStrategyId());
        assertEquals("1d", repository.find("abc").getPeriod());
        assertNull(repository.find("missing"));
        assertTrue(DecimalUtils.eq(DecimalUtils.of("19.5"), repository.find("abc").getBuyHoldReturnPct()));
        BacktestReport payload = repository.load("abc");
        assertEquals("QQQUSD", payload.getSymbol());
        assertEquals(1, payload.getOrders().size());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("0.021"), payload.getOrders().get(0).getFee()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE job_id = 'abc'", Integer.class));

        ReportSummary other = new ReportSummary();
        other.setId("def");
        other.setModifiedAt(NOW);
        ReportOrder otherOrder = new ReportOrder();
        otherOrder.setT(2L);
        otherOrder.setDate("20240103");
        otherOrder.setSide("SELL");
        otherOrder.setPrice(DecimalUtils.of(20));
        otherOrder.setQuantity(DecimalUtils.of(1));
        repository.save(other, Collections.singletonList(otherOrder), Collections.<ReportTrade>emptyList());
        assertEquals("SELL", repository.load("def").getOrders().get(0).getSide());
        assertEquals("BUY", repository.load("abc").getOrders().get(0).getSide());
        repository.delete("def");

        summary.setSymbol("BTCUSDT");
        summary.setReturnPct(null);
        summary.setTradeCount(null);
        repository.save(summary, Collections.<ReportOrder>emptyList(), Collections.<ReportTrade>emptyList());
        assertNull(repository.find("abc").getReturnPct());
        assertNull(repository.find("abc").getTradeCount());
        assertEquals("BTCUSDT", repository.load("abc").getSymbol());
        repository.delete("abc");
        assertNull(repository.find("abc"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM backtest_order WHERE job_id = 'abc'", Integer.class));
    }

    @Test
    void overwritesPaperSnapshot() {
        PaperSessionRepository repository = new PaperSessionRepository(jdbc);
        PaperSession first = paper("p1", "1d", DecimalUtils.of(10000), DecimalUtils.ZERO, DecimalUtils.of(50),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        repository.saveSnapshot(first, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        PaperSession updated = paper("p1", "1h", DecimalUtils.of("9000.5"), DecimalUtils.of("2.5"), DecimalUtils.of(25),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        repository.saveSnapshot(updated, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        PaperSession other = paper("p2", "1d", DecimalUtils.of(8000), DecimalUtils.ONE, DecimalUtils.of(100),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        other.setInitialBalance(DecimalUtils.of(20000));
        other.setStrategyId("s2");
        repository.saveSnapshot(other, Collections.singletonList(
                new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        assertNull(repository.load("p1").getEndedAt());
        repository.markStopped("p1");
        repository.markStopped("p2");

        PaperSession session = repository.load("p1");
        assertEquals("STOPPED", session.getStatus());
        assertNotNull(session.getEndedAt());
        assertEquals("s1", session.getStrategyId());
        assertEquals("1h", session.getPeriod());
        assertNotNull(repository.load("p2"));
        assertEquals("均线交叉", session.getStrategyName());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("9000.5"), session.getBalance()));
        assertNull(session.getAddPct());
        assertEquals(NOW, session.getLastTimestamp());
        assertEquals(1, session.getOrders().size());
        assertEquals("BUY", session.getOrders().get(0).getSide());
        assertEquals("SELL", repository.load("p2").getOrders().get(0).getSide());
        assertEquals(1, session.getPositions().size());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("2.5"), session.getPositions().get(0).getQuantity()));
    }

    private static PaperSession paper(String id, String period, java.math.BigDecimal balance,
            java.math.BigDecimal quantity, java.math.BigDecimal addPct, java.util.List<Order> orders,
            java.util.List<Trade> trades) {
        PaperSession session = new PaperSession();
        session.setId(id);
        session.setStatus("RUNNING");
        session.setSymbol(QQQ.name());
        session.setStrategyId("s1");
        session.setPeriod(period);
        session.setPollSeconds(60L);
        session.setBalance(balance);
        session.setQuantity(quantity);
        session.setLastPrice(DecimalUtils.of("436.78"));
        session.setLastTimestamp(NOW);
        session.setStartedAt(NOW);
        session.setInitialBalance(DecimalUtils.of(10000));
        session.setFeeTemplateId("us-default");
        session.setFeeTemplateName("美股默认");
        session.setFeeMode("RATE");
        session.setFeeValue(DecimalUtils.of("0.001"));
        session.setAddPct(addPct);
        session.setOrderCount(orders == null ? 0 : orders.size());
        session.setTradeCount(trades == null ? 0 : trades.size());
        return session;
    }

    private void clean() {
        jdbc.update("DELETE FROM backtest_trade WHERE job_id IN ('abc','def')");
        jdbc.update("DELETE FROM backtest_order WHERE job_id IN ('abc','def')");
        jdbc.update("DELETE FROM backtest_job WHERE id IN ('abc','def')");
        jdbc.update("DELETE FROM paper_trade WHERE job_id IN ('p1','p2')");
        jdbc.update("DELETE FROM paper_order WHERE job_id IN ('p1','p2')");
        jdbc.update("DELETE FROM paper_job WHERE id IN ('p1','p2')");
        jdbc.update("DELETE FROM strategy WHERE id IN ('s1','s2')");
    }
}
