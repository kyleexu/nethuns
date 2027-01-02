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
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.job.Job;
import com.gantenx.nethuns.job.JobPositions;
import com.gantenx.nethuns.job.JobRepository;
import com.gantenx.nethuns.job.JobStatus;

class JdbcReportRepositoryTest {

    private static final long NOW = 1_798_680_000_000L;
    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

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
        summary.setSymbol("QQQ");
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
        Report payload = repository.load("abc");
        assertEquals("QQQ", payload.getSymbol());
        assertEquals(1, payload.getOrders().size());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("0.021"), payload.getOrders().get(0).getFee()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM job_order WHERE job_id = 'abc'", Integer.class));
        assertEquals("BACKTEST", jdbc.queryForObject("SELECT type FROM job WHERE id = 'abc'", String.class));
        assertNull(jdbc.queryForObject("SELECT broker FROM job_order WHERE job_id = 'abc'", String.class));
        assertNull(jdbc.queryForObject("SELECT ref_order_id FROM job_order WHERE job_id = 'abc'", String.class));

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
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM job_order WHERE job_id = 'abc'", Integer.class));
    }

    @Test
    void overwritesPaperSnapshot() {
        JobRepository repository = new JobRepository(jdbc);
        Job first = paper("p1", "1d", DecimalUtils.of(10000), DecimalUtils.ZERO, DecimalUtils.of(50),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        repository.savePaperSnapshot(first, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        Job updated = paper("p1", "1h", DecimalUtils.of("9000.5"), DecimalUtils.of("2.5"), DecimalUtils.of(25),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        repository.savePaperSnapshot(updated, Collections.singletonList(
                new Order(1L, QQQ, Side.BUY, DecimalUtils.of("436.78"), DecimalUtils.of("2.5"), NOW)),
                Collections.<Trade>emptyList());
        Job other = paper("p2", "1d", DecimalUtils.of(8000), DecimalUtils.ONE, DecimalUtils.of(100),
                Collections.singletonList(
                        new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        other.setInitialBalance(DecimalUtils.of(20000));
        other.setStrategyId("s2");
        repository.savePaperSnapshot(other, Collections.singletonList(
                new Order(1L, QQQ, Side.SELL, DecimalUtils.of(440), DecimalUtils.ONE, NOW)),
                Collections.<Trade>emptyList());
        assertNull(repository.loadPaper("p1").getEndedAt());
        repository.markPaperStopped("p1");
        repository.markPaperStopped("p2");

        Job session = repository.loadPaper("p1");
        session.setPositions(JobPositions.open(session.getOrders()));
        assertEquals(JobStatus.STOPPED, session.getStatus());
        assertNotNull(session.getEndedAt());
        assertEquals("s1", session.getStrategyId());
        assertEquals("1h", session.getPeriod());
        assertNotNull(repository.loadPaper("p2"));
        assertEquals("均线交叉", session.getStrategyName());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("9000.5"), session.getBalance()));
        assertNull(session.getAddPct());
        assertEquals(Long.valueOf(NOW), session.getLastTimestamp());
        assertEquals(1, session.getOrders().size());
        assertEquals("BUY", session.getOrders().get(0).getSide());
        assertNull(session.getOrders().get(0).getBroker());
        assertNull(session.getOrders().get(0).getRefOrderId());
        assertEquals("PAPER", jdbc.queryForObject("SELECT type FROM job WHERE id = 'p1'", String.class));
        assertEquals("SELL", repository.loadPaper("p2").getOrders().get(0).getSide());
        assertEquals(1, session.getPositions().size());
        assertTrue(DecimalUtils.eq(DecimalUtils.of("2.5"), session.getPositions().get(0).getQuantity()));
    }

    private static Job paper(String id, String period, java.math.BigDecimal balance,
            java.math.BigDecimal quantity, java.math.BigDecimal addPct, java.util.List<Order> orders,
            java.util.List<Trade> trades) {
        Job session = new Job();
        session.setId(id);
        session.setStatus(JobStatus.RUNNING);
        session.setType(TradeMode.PAPER);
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
        jdbc.update("DELETE FROM job_trade WHERE job_id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM job_order WHERE job_id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM job WHERE id IN ('abc','def','p1','p2')");
        jdbc.update("DELETE FROM strategy WHERE id IN ('s1','s2')");
    }
}
