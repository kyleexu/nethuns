package com.gantenx.nethuns.paper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;

@Repository
public class PaperSessionRepository {

    private final JdbcTemplate jdbc;

    public PaperSessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveSnapshot(String id, String status, Symbol symbol, String strategyId, String period, long pollSeconds,
            double balance, double quantity, double lastPrice, long lastTimestamp, long startedAt, double initialBalance,
            String feeTemplateId, String feeTemplateName, String feeMode, double feeValue, double addPct, List<Order> orders,
            List<Position> positions) {
        long now = System.currentTimeMillis();
        jdbc.update(
                "INSERT INTO paper_session (id, status, symbol, strategy_id, period, poll_seconds, balance, quantity, last_price, "
                        + "last_timestamp, started_at, updated_at, initial_balance, fee_template_id, fee_template_name, "
                        + "fee_mode, fee_value, add_pct) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "status=excluded.status, symbol=excluded.symbol, strategy_id=excluded.strategy_id, "
                        + "period=excluded.period, poll_seconds=excluded.poll_seconds, "
                        + "balance=excluded.balance, quantity=excluded.quantity, last_price=excluded.last_price, "
                        + "last_timestamp=excluded.last_timestamp, started_at=excluded.started_at, "
                        + "updated_at=excluded.updated_at, initial_balance=excluded.initial_balance, "
                        + "fee_template_id=excluded.fee_template_id, fee_template_name=excluded.fee_template_name, "
                        + "fee_mode=excluded.fee_mode, fee_value=excluded.fee_value, add_pct=excluded.add_pct",
                id, status, symbol == null ? null : symbol.name(), strategyId, period == null || period.trim().isEmpty() ? "1d" : period,
                pollSeconds, balance, quantity, lastPrice, lastTimestamp, startedAt, now, initialBalance, feeTemplateId,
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

    public List<Map<String, Object>> list() {
        List<Map<String, Object>> sessions = jdbc.query("SELECT * FROM paper_session ORDER BY started_at DESC, updated_at DESC",
                sessionMapper());
        for (Map<String, Object> session : sessions) {
            session.put("strategyName", strategyName(session.get("strategyId")));
        }
        return sessions;
    }

    public Map<String, Object> load(String id) {
        List<Map<String, Object>> sessions = jdbc.query("SELECT * FROM paper_session WHERE id = ?", sessionMapper(), id);
        if (sessions.isEmpty()) {
            return null;
        }
        Map<String, Object> session = sessions.get(0);
        session.put("strategyName", strategyName(session.get("strategyId")));
        session.put("orders", jdbc.query("SELECT * FROM paper_order WHERE session_id = ? ORDER BY timestamp",
                new RowMapper<Map<String, Object>>() {
                    @Override
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                        Map<String, Object> row = new LinkedHashMap<String, Object>();
                        row.put("orderId", rs.getLong("order_id"));
                        row.put("t", rs.getLong("timestamp"));
                        row.put("side", rs.getString("side"));
                        row.put("price", rs.getDouble("price"));
                        row.put("quantity", rs.getDouble("quantity"));
                        return row;
                    }
                }, id));
        session.put("positions", jdbc.query("SELECT * FROM paper_position WHERE session_id = ? ORDER BY timestamp",
                new RowMapper<Map<String, Object>>() {
                    @Override
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                        Map<String, Object> row = new LinkedHashMap<String, Object>();
                        row.put("orderId", rs.getLong("order_id"));
                        row.put("price", rs.getDouble("price"));
                        row.put("quantity", rs.getDouble("quantity"));
                        row.put("buyFee", rs.getDouble("buy_fee"));
                        row.put("t", rs.getLong("timestamp"));
                        return row;
                    }
                }, id));
        return session;
    }

    public void markStopped() {
        jdbc.update("UPDATE paper_session SET status = ?, updated_at = ? WHERE status = ?", "STOPPED",
                System.currentTimeMillis(), "RUNNING");
    }

    public void markStopped(String id) {
        jdbc.update("UPDATE paper_session SET status = ?, updated_at = ? WHERE id = ?", "STOPPED",
                System.currentTimeMillis(), id);
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM paper_order WHERE session_id = ?", id);
        jdbc.update("DELETE FROM paper_position WHERE session_id = ?", id);
        jdbc.update("DELETE FROM paper_session WHERE id = ?", id);
    }

    private RowMapper<Map<String, Object>> sessionMapper() {
        return new RowMapper<Map<String, Object>>() {
            @Override
            public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("id", rs.getString("id"));
                row.put("status", rs.getString("status"));
                row.put("symbol", rs.getString("symbol"));
                row.put("strategyId", rs.getString("strategy_id"));
                String period = rs.getString("period");
                row.put("period", period == null || period.trim().isEmpty() ? "1d" : period);
                row.put("pollSeconds", rs.getLong("poll_seconds"));
                row.put("balance", rs.getDouble("balance"));
                row.put("quantity", rs.getDouble("quantity"));
                row.put("lastPrice", rs.getDouble("last_price"));
                row.put("lastTimestamp", rs.getLong("last_timestamp"));
                row.put("startedAt", rs.getLong("started_at"));
                row.put("updatedAt", rs.getLong("updated_at"));
                double initialBalance = rs.getDouble("initial_balance");
                row.put("initialBalance", rs.wasNull() || initialBalance <= 0 ? 10000.0 : initialBalance);
                row.put("feeTemplateId", rs.getString("fee_template_id"));
                row.put("feeTemplateName", rs.getString("fee_template_name"));
                row.put("feeMode", rs.getString("fee_mode"));
                double feeValue = rs.getDouble("fee_value");
                row.put("feeValue", rs.wasNull() ? 0.001 : feeValue);
                double addPct = rs.getDouble("add_pct");
                if (!rs.wasNull()) {
                    row.put("addPct", addPct);
                }
                return row;
            }
        };
    }

    private String strategyName(Object strategyId) {
        if (strategyId == null) {
            return null;
        }
        String id = String.valueOf(strategyId).trim();
        if (id.isEmpty()) {
            return null;
        }
        List<String> names = jdbc.query("SELECT name FROM strategy WHERE id = ?",
                new RowMapper<String>() {
                    @Override
                    public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                        return rs.getString("name");
                    }
                }, id);
        return names.isEmpty() ? null : names.get(0);
    }
}
