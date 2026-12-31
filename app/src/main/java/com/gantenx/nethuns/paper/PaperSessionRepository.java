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

    public static final String DEFAULT_ID = "default";

    private final JdbcTemplate jdbc;

    public PaperSessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveSnapshot(String status, Symbol symbol, String strategyId, long pollSeconds, double balance,
            double quantity, double lastPrice, long lastTimestamp, long startedAt, List<Order> orders,
            List<Position> positions) {
        long now = System.currentTimeMillis();
        jdbc.update(
                "INSERT INTO paper_session (id, status, symbol, strategy_id, poll_seconds, balance, quantity, last_price, "
                        + "last_timestamp, started_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "status=excluded.status, symbol=excluded.symbol, strategy_id=excluded.strategy_id, "
                        + "poll_seconds=excluded.poll_seconds, "
                        + "balance=excluded.balance, quantity=excluded.quantity, last_price=excluded.last_price, "
                        + "last_timestamp=excluded.last_timestamp, started_at=excluded.started_at, "
                        + "updated_at=excluded.updated_at",
                DEFAULT_ID, status, symbol == null ? null : symbol.name(), strategyId, pollSeconds, balance, quantity,
                lastPrice, lastTimestamp, startedAt, now);
        jdbc.update("DELETE FROM paper_order WHERE session_id = ?", DEFAULT_ID);
        jdbc.update("DELETE FROM paper_position WHERE session_id = ?", DEFAULT_ID);
        if (orders != null) {
            for (Order order : orders) {
                jdbc.update(
                        "INSERT INTO paper_order (session_id, order_id, timestamp, side, price, quantity) VALUES (?,?,?,?,?,?)",
                        DEFAULT_ID, order.getOrderId(), order.getTimestamp(), order.getType().name(), order.getPrice(),
                        order.getQuantity());
            }
        }
        if (positions != null) {
            for (Position position : positions) {
                jdbc.update(
                        "INSERT INTO paper_position (session_id, order_id, price, quantity, buy_fee, timestamp) VALUES (?,?,?,?,?,?)",
                        DEFAULT_ID, position.getOrderId(), position.getPrice(), position.getQuantity(),
                        position.getBuyFee(), position.getTimestamp());
            }
        }
    }

    public Map<String, Object> load() {
        List<Map<String, Object>> sessions = jdbc.query("SELECT * FROM paper_session WHERE id = ?",
                new RowMapper<Map<String, Object>>() {
                    @Override
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                        Map<String, Object> row = new LinkedHashMap<String, Object>();
                        row.put("id", rs.getString("id"));
                        row.put("status", rs.getString("status"));
                        row.put("symbol", rs.getString("symbol"));
                        row.put("strategyId", rs.getString("strategy_id"));
                        row.put("pollSeconds", rs.getLong("poll_seconds"));
                        row.put("balance", rs.getDouble("balance"));
                        row.put("quantity", rs.getDouble("quantity"));
                        row.put("lastPrice", rs.getDouble("last_price"));
                        row.put("lastTimestamp", rs.getLong("last_timestamp"));
                        row.put("startedAt", rs.getLong("started_at"));
                        row.put("updatedAt", rs.getLong("updated_at"));
                        return row;
                    }
                }, DEFAULT_ID);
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
                }, DEFAULT_ID));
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
                }, DEFAULT_ID));
        return session;
    }

    public void markStopped() {
        jdbc.update("UPDATE paper_session SET status = ?, updated_at = ? WHERE id = ?", "STOPPED",
                System.currentTimeMillis(), DEFAULT_ID);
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
