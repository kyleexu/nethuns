package com.gantenx.nethuns.report;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReportRepository implements ReportRepository {

    private final JdbcTemplate jdbc;

    public JdbcReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void upsert(ReportSummary summary, String payloadJson) {
        jdbc.update(
                "INSERT INTO report (id, file_name, relative_path, symbol, strategy, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, "
                        + "modified_at, payload_json) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "file_name=excluded.file_name, relative_path=excluded.relative_path, "
                        + "symbol=excluded.symbol, strategy=excluded.strategy, "
                        + "strategy_id=excluded.strategy_id, period=excluded.period, "
                        + "start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, buy_hold_return_pct=excluded.buy_hold_return_pct, "
                        + "trade_count=excluded.trade_count, "
                        + "order_count=excluded.order_count, exported_at=excluded.exported_at, "
                        + "modified_at=excluded.modified_at, payload_json=excluded.payload_json",
                summary.getId(), summary.getFileName(), summary.getRelativePath(), summary.getSymbol(),
                summary.getStrategy(), summary.getStrategyId(), summary.getPeriod(),
                summary.getStartDate(), summary.getEndDate(), summary.getInitialBalance(), summary.getFinalBalance(),
                summary.getReturnPct(), summary.getBuyHoldReturnPct(),
                summary.getTradeCount(), summary.getOrderCount(), summary.getExportedAt(),
                summary.getModifiedAt(), payloadJson);
        replaceOrders(summary.getId(), ordersOf(ReportJson.parse(payloadJson)));
    }

    private static final String SELECT = "SELECT id, file_name, relative_path, symbol, strategy, strategy_id, period, start_date, end_date, initial_balance, "
                + "final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, modified_at "
                + "FROM report";

    private static final RowMapper<ReportSummary> MAPPER = new RowMapper<ReportSummary>() {
            @Override
            public ReportSummary mapRow(ResultSet rs, int rowNum) throws SQLException {
                ReportSummary summary = new ReportSummary();
                summary.setId(rs.getString("id"));
                summary.setFileName(rs.getString("file_name"));
                summary.setRelativePath(rs.getString("relative_path"));
                summary.setSymbol(rs.getString("symbol"));
                summary.setStrategy(rs.getString("strategy"));
                summary.setStrategyId(rs.getString("strategy_id"));
                summary.setPeriod(rs.getString("period"));
                summary.setStartDate(rs.getString("start_date"));
                summary.setEndDate(rs.getString("end_date"));
                summary.setInitialBalance(getDouble(rs, "initial_balance"));
                summary.setFinalBalance(getDouble(rs, "final_balance"));
                summary.setReturnPct(getDouble(rs, "return_pct"));
                summary.setBuyHoldReturnPct(getDouble(rs, "buy_hold_return_pct"));
                summary.setTradeCount(getInt(rs, "trade_count"));
                summary.setOrderCount(getInt(rs, "order_count"));
                summary.setExportedAt(rs.getString("exported_at"));
                summary.setModifiedAt(rs.getLong("modified_at"));
                return summary;
            }
        };

    @Override
    public List<ReportSummary> list() {
        return jdbc.query(SELECT + " ORDER BY modified_at DESC", MAPPER);
    }

    @Override
    public ReportSummary find(String id) {
        List<ReportSummary> rows = jdbc.query(SELECT + " WHERE id = ?", MAPPER, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public void delete(String id) {
        jdbc.update("DELETE FROM backtest_order WHERE report_id = ?", id);
        jdbc.update("DELETE FROM report WHERE id = ?", id);
    }

    @Override
    public Map<String, Object> load(String id) {
        List<String> rows = jdbc.query("SELECT payload_json FROM report WHERE id = ?", new RowMapper<String>() {
            @Override
            public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                return rs.getString("payload_json");
            }
        }, id);
        if (rows.isEmpty()) {
            throw new ReportNotFoundException("report not found");
        }
        Map<String, Object> payload = ReportJson.parse(rows.get(0));
        List<Map<String, Object>> stored = loadOrders(id);
        if (stored.isEmpty()) {
            List<Map<String, Object>> embedded = ordersOf(payload);
            if (!embedded.isEmpty()) {
                replaceOrders(id, embedded);
                stored = loadOrders(id);
            }
        }
        payload.put("orders", stored);
        return payload;
    }

    private void replaceOrders(String reportId, List<Map<String, Object>> orders) {
        jdbc.update("DELETE FROM backtest_order WHERE report_id = ?", reportId);
        for (int i = 0; i < orders.size(); i++) {
            Map<String, Object> order = orders.get(i);
            jdbc.update(
                    "INSERT INTO backtest_order (report_id, order_index, timestamp, trade_date, side, price, quantity) "
                            + "VALUES (?,?,?,?,?,?,?)",
                    reportId, i, asLong(order.get("t")), asString(order.get("date")), asString(order.get("side")),
                    asDouble(order.get("price")), asDouble(order.get("quantity")));
        }
    }

    private List<Map<String, Object>> loadOrders(String reportId) {
        return jdbc.query(
                "SELECT timestamp, trade_date, side, price, quantity FROM backtest_order WHERE report_id = ? ORDER BY order_index",
                new RowMapper<Map<String, Object>>() {
                    @Override
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                        Map<String, Object> row = new LinkedHashMap<String, Object>();
                        row.put("t", rs.getLong("timestamp"));
                        row.put("date", rs.getString("trade_date"));
                        row.put("side", rs.getString("side"));
                        row.put("price", rs.getDouble("price"));
                        row.put("quantity", rs.getDouble("quantity"));
                        return row;
                    }
                }, reportId);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> ordersOf(Map<String, Object> payload) {
        Object raw = payload == null ? null : payload.get("orders");
        if (!(raw instanceof List)) {
            return new ArrayList<Map<String, Object>>();
        }
        List<Map<String, Object>> orders = new ArrayList<Map<String, Object>>();
        for (Object item : (List<Object>) raw) {
            if (item instanceof Map) {
                orders.add((Map<String, Object>) item);
            }
        }
        return orders;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }

    private static Double asDouble(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : null;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Double getDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer getInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
