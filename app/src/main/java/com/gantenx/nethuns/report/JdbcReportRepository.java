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
    public void save(ReportSummary summary, String paramsJson, String payloadJson, List<Map<String, Object>> orders,
            List<Map<String, Object>> trades) {
        if (payloadJson == null || payloadJson.trim().isEmpty()) {
            String existing = payloadJson(summary.getId());
            payloadJson = existing == null || existing.trim().isEmpty() ? "{}" : existing;
        }
        jdbc.update(
                "INSERT INTO report (id, file_name, relative_path, symbol, strategy, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, "
                        + "modified_at, payload_json, params_json, fees, win_count, loss_count, win_rate, max_drawdown_pct) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "file_name=excluded.file_name, relative_path=excluded.relative_path, "
                        + "symbol=excluded.symbol, strategy=excluded.strategy, "
                        + "strategy_id=excluded.strategy_id, period=excluded.period, "
                        + "start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, buy_hold_return_pct=excluded.buy_hold_return_pct, "
                        + "trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "exported_at=excluded.exported_at, modified_at=excluded.modified_at, "
                        + "payload_json=excluded.payload_json, params_json=excluded.params_json, fees=excluded.fees, "
                        + "win_count=excluded.win_count, loss_count=excluded.loss_count, win_rate=excluded.win_rate, "
                        + "max_drawdown_pct=excluded.max_drawdown_pct",
                summary.getId(), summary.getFileName(), summary.getRelativePath(), summary.getSymbol(),
                summary.getStrategy(), summary.getStrategyId(), summary.getPeriod(), summary.getStartDate(),
                summary.getEndDate(), summary.getInitialBalance(), summary.getFinalBalance(), summary.getReturnPct(),
                summary.getBuyHoldReturnPct(), summary.getTradeCount(), summary.getOrderCount(), summary.getExportedAt(),
                summary.getModifiedAt(), payloadJson, paramsJson, summary.getFees(), summary.getWinCount(),
                summary.getLossCount(), summary.getWinRate(), summary.getMaxDrawdownPct());
        replaceOrders(summary.getId(), orders);
        replaceTrades(summary.getId(), trades);
    }

    private static final String SELECT =
            "SELECT id, file_name, relative_path, symbol, strategy, strategy_id, period, start_date, end_date, initial_balance, "
                    + "final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, modified_at, "
                    + "params_json, fees, win_count, loss_count, win_rate, max_drawdown_pct FROM report";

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
            summary.setParamsJson(rs.getString("params_json"));
            summary.setFees(getDouble(rs, "fees"));
            summary.setWinCount(getInt(rs, "win_count"));
            summary.setLossCount(getInt(rs, "loss_count"));
            summary.setWinRate(getDouble(rs, "win_rate"));
            summary.setMaxDrawdownPct(getDouble(rs, "max_drawdown_pct"));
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
        jdbc.update("DELETE FROM backtest_trade WHERE report_id = ?", id);
        jdbc.update("DELETE FROM backtest_order WHERE report_id = ?", id);
        jdbc.update("DELETE FROM report WHERE id = ?", id);
    }

    @Override
    public String payloadJson(String id) {
        return payloadJsonInternal(id);
    }

    @Override
    public Map<String, Object> load(String id) {
        ReportSummary summary = find(id);
        if (summary == null) {
            throw new ReportNotFoundException("report not found");
        }
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        String storedPayload = payloadJsonInternal(id);
        if (storedPayload != null && !storedPayload.trim().isEmpty()) {
            payload.putAll(ReportJson.parse(storedPayload));
        }
        payload.put("id", summary.getId());
        payload.put("symbol", summary.getSymbol());
        payload.put("strategy", summary.getStrategy());
        payload.put("strategyId", summary.getStrategyId());
        payload.put("period", summary.getPeriod());
        payload.put("startDate", summary.getStartDate());
        payload.put("endDate", summary.getEndDate());
        if (summary.getParamsJson() != null && !summary.getParamsJson().trim().isEmpty()) {
            payload.put("paramsJson", summary.getParamsJson());
        }
        payload.put("summary", summaryMap(summary, asMap(payload.get("summary"))));
        List<Map<String, Object>> orders = loadOrders(id);
        if (orders.isEmpty()) {
            orders = ordersOf(payload);
            if (!orders.isEmpty()) {
                replaceOrders(id, orders);
            }
        }
        List<Map<String, Object>> trades = loadTrades(id);
        if (trades.isEmpty()) {
            trades = tradesOf(payload);
            if (!trades.isEmpty()) {
                replaceTrades(id, trades);
            }
        }
        payload.put("orders", orders);
        payload.put("trades", trades);
        return payload;
    }

    private String payloadJsonInternal(String id) {
        List<String> rows = jdbc.query("SELECT payload_json FROM report WHERE id = ?", new RowMapper<String>() {
            @Override
            public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                return rs.getString("payload_json");
            }
        }, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Map<String, Object> summaryMap(ReportSummary summary, Map<String, Object> stored) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        if (stored != null) {
            map.putAll(stored);
        }
        put(map, "initialBalance", summary.getInitialBalance());
        put(map, "finalBalance", summary.getFinalBalance());
        put(map, "returnPct", summary.getReturnPct());
        put(map, "buyHoldReturnPct", summary.getBuyHoldReturnPct());
        put(map, "tradeCount", summary.getTradeCount());
        put(map, "orderCount", summary.getOrderCount());
        put(map, "fees", summary.getFees());
        put(map, "winCount", summary.getWinCount());
        put(map, "lossCount", summary.getLossCount());
        put(map, "winRate", summary.getWinRate());
        put(map, "maxDrawdownPct", summary.getMaxDrawdownPct());
        return map;
    }

    private void replaceOrders(String reportId, List<Map<String, Object>> orders) {
        jdbc.update("DELETE FROM backtest_order WHERE report_id = ?", reportId);
        if (orders == null) {
            return;
        }
        for (int i = 0; i < orders.size(); i++) {
            Map<String, Object> order = orders.get(i);
            jdbc.update(
                    "INSERT INTO backtest_order (report_id, order_index, timestamp, trade_date, side, price, quantity) "
                            + "VALUES (?,?,?,?,?,?,?)",
                    reportId, i, asLong(order.get("t")), asString(order.get("date")), asString(order.get("side")),
                    asDouble(order.get("price")), asDouble(order.get("quantity")));
        }
    }

    private void replaceTrades(String reportId, List<Map<String, Object>> trades) {
        jdbc.update("DELETE FROM backtest_trade WHERE report_id = ?", reportId);
        if (trades == null) {
            return;
        }
        for (int i = 0; i < trades.size(); i++) {
            Map<String, Object> trade = trades.get(i);
            jdbc.update(
                    "INSERT INTO backtest_trade (report_id, trade_index, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    reportId, i, asLong(trade.get("buyTime")), asLong(trade.get("sellTime")),
                    asString(trade.get("buyDate")), asString(trade.get("sellDate")), asDouble(trade.get("buyPrice")),
                    asDouble(trade.get("sellPrice")), asDouble(trade.get("quantity")), asDouble(trade.get("profit")),
                    asDouble(trade.get("profitRate")), asLong(trade.get("holdDays")));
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

    private List<Map<String, Object>> loadTrades(String reportId) {
        return jdbc.query(
                "SELECT buy_date, sell_date, buy_price, sell_price, quantity, profit, profit_rate, hold_days "
                        + "FROM backtest_trade WHERE report_id = ? ORDER BY trade_index",
                new RowMapper<Map<String, Object>>() {
                    @Override
                    public Map<String, Object> mapRow(ResultSet rs, int rowNum) throws SQLException {
                        Map<String, Object> row = new LinkedHashMap<String, Object>();
                        row.put("buyDate", rs.getString("buy_date"));
                        row.put("sellDate", rs.getString("sell_date"));
                        row.put("buyPrice", rs.getDouble("buy_price"));
                        row.put("sellPrice", rs.getDouble("sell_price"));
                        row.put("quantity", rs.getDouble("quantity"));
                        row.put("profit", rs.getDouble("profit"));
                        row.put("profitRate", rs.getDouble("profit_rate"));
                        row.put("holdDays", rs.getLong("hold_days"));
                        return row;
                    }
                }, reportId);
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> ordersOf(Map<String, Object> payload) {
        return mapsOf(payload == null ? null : payload.get("orders"));
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> tradesOf(Map<String, Object> payload) {
        return mapsOf(payload == null ? null : payload.get("trades"));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> mapsOf(Object raw) {
        if (!(raw instanceof List)) {
            return new ArrayList<Map<String, Object>>();
        }
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        for (Object item : (List<Object>) raw) {
            if (item instanceof Map) {
                rows.add((Map<String, Object>) item);
            }
        }
        return rows;
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        return new LinkedHashMap<String, Object>();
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
