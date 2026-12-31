package com.gantenx.nethuns.paper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.fee.FeeTemplateService;

@Repository
public class PaperSessionRepository {

    private final JdbcTemplate jdbc;

    public PaperSessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveSnapshot(String id, String status, Symbol symbol, String strategyId, String period, long pollSeconds,
            BigDecimal balance, BigDecimal quantity, BigDecimal lastPrice, long lastTimestamp, long startedAt,
            BigDecimal initialBalance, String feeTemplateId, String feeTemplateName, String feeMode, BigDecimal feeValue,
            BigDecimal addPct, List<Order> orders, List<Position> positions) {
        long now = System.currentTimeMillis();
        Long endedAt = "STOPPED".equals(status) ? Long.valueOf(now) : null;
        jdbc.update(
                "INSERT INTO paper_session (id, status, symbol, strategy_id, period, poll_seconds, balance, quantity, last_price, "
                        + "last_timestamp, started_at, updated_at, ended_at, initial_balance, fee_template_id, fee_template_name, "
                        + "fee_mode, fee_value, add_pct) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "status=excluded.status, symbol=excluded.symbol, strategy_id=excluded.strategy_id, "
                        + "period=excluded.period, poll_seconds=excluded.poll_seconds, "
                        + "balance=excluded.balance, quantity=excluded.quantity, last_price=excluded.last_price, "
                        + "last_timestamp=excluded.last_timestamp, started_at=excluded.started_at, "
                        + "updated_at=excluded.updated_at, ended_at=CASE WHEN excluded.status = 'STOPPED' THEN "
                        + "COALESCE(paper_session.ended_at, excluded.ended_at) ELSE NULL END, "
                        + "initial_balance=excluded.initial_balance, "
                        + "fee_template_id=excluded.fee_template_id, fee_template_name=excluded.fee_template_name, "
                        + "fee_mode=excluded.fee_mode, fee_value=excluded.fee_value, add_pct=excluded.add_pct",
                id, status, symbol == null ? null : symbol.name(), strategyId, period == null || period.trim().isEmpty() ? "1d" : period,
                pollSeconds, balance, quantity, lastPrice, lastTimestamp, startedAt, now, endedAt, initialBalance, feeTemplateId,
                feeTemplateName, feeMode, feeValue, addPct);
        jdbc.update("DELETE FROM paper_order WHERE session_id = ?", id);
        jdbc.update("DELETE FROM paper_position WHERE session_id = ?", id);
        if (orders != null) {
            for (Order order : orders) {
                jdbc.update(
                        "INSERT INTO paper_order (session_id, order_id, timestamp, side, price, quantity) VALUES (?,?,?,?,?,?)",
                        id, order.getOrderId(), order.getTimestamp(), order.getType().name(), order.getPrice(),
                        order.getQuantity());
            }
        }
        if (positions != null) {
            for (Position position : positions) {
                jdbc.update(
                        "INSERT INTO paper_position (session_id, order_id, price, quantity, buy_fee, timestamp) VALUES (?,?,?,?,?,?)",
                        id, position.getOrderId(), position.getPrice(), position.getQuantity(), position.getBuyFee(),
                        position.getTimestamp());
            }
        }
    }

    public List<PaperSession> list() {
        List<PaperSession> sessions = jdbc.query("SELECT * FROM paper_session ORDER BY started_at DESC, updated_at DESC",
                sessionMapper());
        for (PaperSession session : sessions) {
            session.setStrategyName(strategyName(session.getStrategyId()));
        }
        return sessions;
    }

    public PaperSession load(String id) {
        List<PaperSession> sessions = jdbc.query("SELECT * FROM paper_session WHERE id = ?", sessionMapper(), id);
        if (sessions.isEmpty()) {
            return null;
        }
        PaperSession session = sessions.get(0);
        session.setStrategyName(strategyName(session.getStrategyId()));
        session.setOrders(jdbc.query("SELECT * FROM paper_order WHERE session_id = ? ORDER BY timestamp",
                new RowMapper<PaperOrder>() {
                    @Override
                    public PaperOrder mapRow(ResultSet rs, int rowNum) throws SQLException {
                        PaperOrder row = new PaperOrder();
                        row.setOrderId(rs.getLong("order_id"));
                        row.setT(rs.getLong("timestamp"));
                        row.setSide(rs.getString("side"));
                        row.setPrice(getDecimal(rs, "price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        return row;
                    }
                }, id));
        session.setPositions(jdbc.query("SELECT * FROM paper_position WHERE session_id = ? ORDER BY timestamp",
                new RowMapper<PaperPosition>() {
                    @Override
                    public PaperPosition mapRow(ResultSet rs, int rowNum) throws SQLException {
                        PaperPosition row = new PaperPosition();
                        row.setOrderId(rs.getLong("order_id"));
                        row.setPrice(getDecimal(rs, "price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        row.setBuyFee(getDecimal(rs, "buy_fee"));
                        row.setT(rs.getLong("timestamp"));
                        return row;
                    }
                }, id));
        return session;
    }

    public void markStopped() {
        long now = System.currentTimeMillis();
        jdbc.update("UPDATE paper_session SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE status = ?",
                "STOPPED", now, now, "RUNNING");
    }

    public void markStopped(String id) {
        long now = System.currentTimeMillis();
        jdbc.update("UPDATE paper_session SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE id = ?",
                "STOPPED", now, now, id);
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM paper_order WHERE session_id = ?", id);
        jdbc.update("DELETE FROM paper_position WHERE session_id = ?", id);
        jdbc.update("DELETE FROM paper_session WHERE id = ?", id);
    }

    private RowMapper<PaperSession> sessionMapper() {
        return new RowMapper<PaperSession>() {
            @Override
            public PaperSession mapRow(ResultSet rs, int rowNum) throws SQLException {
                PaperSession row = new PaperSession();
                row.setId(rs.getString("id"));
                row.setStatus(rs.getString("status"));
                row.setSymbol(rs.getString("symbol"));
                row.setStrategyId(rs.getString("strategy_id"));
                String period = rs.getString("period");
                row.setPeriod(period == null || period.trim().isEmpty() ? "1d" : period);
                row.setPollSeconds(rs.getLong("poll_seconds"));
                row.setBalance(getDecimal(rs, "balance"));
                row.setQuantity(getDecimal(rs, "quantity"));
                row.setLastPrice(getDecimal(rs, "last_price"));
                row.setLastTimestamp(rs.getLong("last_timestamp"));
                row.setStartedAt(rs.getLong("started_at"));
                row.setUpdatedAt(rs.getLong("updated_at"));
                long endedAt = rs.getLong("ended_at");
                row.setEndedAt(rs.wasNull() ? null : Long.valueOf(endedAt));
                BigDecimal initialBalance = getDecimal(rs, "initial_balance");
                row.setInitialBalance(initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)
                        ? FeeTemplateService.DEFAULT_INITIAL_BALANCE : initialBalance);
                row.setFeeTemplateId(rs.getString("fee_template_id"));
                row.setFeeTemplateName(rs.getString("fee_template_name"));
                row.setFeeMode(rs.getString("fee_mode"));
                BigDecimal feeValue = getDecimal(rs, "fee_value");
                row.setFeeValue(feeValue == null ? DecimalUtils.of("0.001") : feeValue);
                BigDecimal addPct = getDecimal(rs, "add_pct");
                if (addPct != null) {
                    row.setAddPct(addPct);
                }
                return row;
            }
        };
    }

    private String strategyName(String strategyId) {
        if (strategyId == null || strategyId.trim().isEmpty()) {
            return null;
        }
        List<String> names = jdbc.query("SELECT name FROM strategy WHERE id = ?",
                new RowMapper<String>() {
                    @Override
                    public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                        return rs.getString("name");
                    }
                }, strategyId.trim());
        return names.isEmpty() ? null : names.get(0);
    }

    private static BigDecimal getDecimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }
}
