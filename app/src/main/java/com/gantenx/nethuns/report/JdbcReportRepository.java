package com.gantenx.nethuns.report;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Summary;

@Repository
public class JdbcReportRepository implements ReportRepository {

    private final JdbcTemplate jdbc;

    public JdbcReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(ReportSummary summary, String paramsJson, List<ReportOrder> orders, List<ReportTrade> trades) {
        jdbc.update(
                "INSERT INTO report (id, symbol, strategy, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, "
                        + "modified_at, params_json, fees, win_count, loss_count, win_rate, max_drawdown_pct) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "symbol=excluded.symbol, strategy=excluded.strategy, "
                        + "strategy_id=excluded.strategy_id, period=excluded.period, "
                        + "start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, buy_hold_return_pct=excluded.buy_hold_return_pct, "
                        + "trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "exported_at=excluded.exported_at, modified_at=excluded.modified_at, "
                        + "params_json=excluded.params_json, fees=excluded.fees, "
                        + "win_count=excluded.win_count, loss_count=excluded.loss_count, win_rate=excluded.win_rate, "
                        + "max_drawdown_pct=excluded.max_drawdown_pct",
                summary.getId(), summary.getSymbol(), summary.getStrategy(), summary.getStrategyId(), summary.getPeriod(),
                summary.getStartDate(), summary.getEndDate(), summary.getInitialBalance(), summary.getFinalBalance(),
                summary.getReturnPct(), summary.getBuyHoldReturnPct(), summary.getTradeCount(), summary.getOrderCount(),
                summary.getExportedAt(), summary.getModifiedAt(), paramsJson, summary.getFees(), summary.getWinCount(),
                summary.getLossCount(), summary.getWinRate(), summary.getMaxDrawdownPct());
        replaceOrders(summary.getId(), orders);
        replaceTrades(summary.getId(), trades);
    }

    private static final String SELECT =
            "SELECT id, symbol, strategy, strategy_id, period, start_date, end_date, initial_balance, "
                    + "final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, exported_at, modified_at, "
                    + "params_json, fees, win_count, loss_count, win_rate, max_drawdown_pct FROM report";

    private static final RowMapper<ReportSummary> MAPPER = new RowMapper<ReportSummary>() {
        @Override
        public ReportSummary mapRow(ResultSet rs, int rowNum) throws SQLException {
            ReportSummary summary = new ReportSummary();
            summary.setId(rs.getString("id"));
            summary.setSymbol(rs.getString("symbol"));
            summary.setStrategy(rs.getString("strategy"));
            summary.setStrategyId(rs.getString("strategy_id"));
            summary.setPeriod(rs.getString("period"));
            summary.setStartDate(rs.getString("start_date"));
            summary.setEndDate(rs.getString("end_date"));
            summary.setInitialBalance(getDecimal(rs, "initial_balance"));
            summary.setFinalBalance(getDecimal(rs, "final_balance"));
            summary.setReturnPct(getDecimal(rs, "return_pct"));
            summary.setBuyHoldReturnPct(getDecimal(rs, "buy_hold_return_pct"));
            summary.setTradeCount(getInt(rs, "trade_count"));
            summary.setOrderCount(getInt(rs, "order_count"));
            summary.setExportedAt(rs.getString("exported_at"));
            summary.setModifiedAt(rs.getLong("modified_at"));
            summary.setParamsJson(rs.getString("params_json"));
            summary.setFees(getDecimal(rs, "fees"));
            summary.setWinCount(getInt(rs, "win_count"));
            summary.setLossCount(getInt(rs, "loss_count"));
            summary.setWinRate(getDecimal(rs, "win_rate"));
            summary.setMaxDrawdownPct(getDecimal(rs, "max_drawdown_pct"));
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
    public BacktestReport load(String id) {
        ReportSummary summary = find(id);
        if (summary == null) {
            throw new ReportNotFoundException("report not found");
        }
        BacktestReport payload = new BacktestReport();
        payload.setId(summary.getId());
        payload.setSymbol(summary.getSymbol());
        payload.setStrategy(summary.getStrategy());
        payload.setStrategyId(summary.getStrategyId());
        payload.setPeriod(summary.getPeriod());
        payload.setStartDate(summary.getStartDate());
        payload.setEndDate(summary.getEndDate());
        payload.setSummary(statsOf(summary));
        payload.setOrders(loadOrders(id));
        payload.setTrades(loadTrades(id));
        return payload;
    }

    private Summary statsOf(ReportSummary summary) {
        Summary stats = new Summary();
        stats.setInitialBalance(summary.getInitialBalance());
        stats.setFinalBalance(summary.getFinalBalance());
        stats.setReturnPct(summary.getReturnPct());
        stats.setBuyHoldReturnPct(summary.getBuyHoldReturnPct());
        stats.setTradeCount(summary.getTradeCount() == null ? 0 : summary.getTradeCount());
        stats.setOrderCount(summary.getOrderCount() == null ? 0 : summary.getOrderCount());
        stats.setFees(summary.getFees());
        stats.setWinCount(summary.getWinCount() == null ? 0 : summary.getWinCount());
        stats.setLossCount(summary.getLossCount() == null ? 0 : summary.getLossCount());
        stats.setWinRate(summary.getWinRate());
        stats.setMaxDrawdownPct(summary.getMaxDrawdownPct());
        return stats;
    }

    private void replaceOrders(String reportId, List<ReportOrder> orders) {
        jdbc.update("DELETE FROM backtest_order WHERE report_id = ?", reportId);
        if (orders == null) {
            return;
        }
        for (int i = 0; i < orders.size(); i++) {
            ReportOrder order = orders.get(i);
            jdbc.update(
                    "INSERT INTO backtest_order (report_id, order_index, timestamp, trade_date, side, price, quantity) "
                            + "VALUES (?,?,?,?,?,?,?)",
                    reportId, i, order.getT(), order.getDate(), order.getSide(), order.getPrice(), order.getQuantity());
        }
    }

    private void replaceTrades(String reportId, List<ReportTrade> trades) {
        jdbc.update("DELETE FROM backtest_trade WHERE report_id = ?", reportId);
        if (trades == null) {
            return;
        }
        for (int i = 0; i < trades.size(); i++) {
            ReportTrade trade = trades.get(i);
            jdbc.update(
                    "INSERT INTO backtest_trade (report_id, trade_index, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    reportId, i, trade.getBuyTime(), trade.getSellTime(), trade.getBuyDate(), trade.getSellDate(),
                    trade.getBuyPrice(), trade.getSellPrice(), trade.getQuantity(), trade.getProfit(),
                    trade.getProfitRate(), trade.getHoldDays());
        }
    }

    private List<ReportOrder> loadOrders(String reportId) {
        return jdbc.query(
                "SELECT timestamp, trade_date, side, price, quantity FROM backtest_order WHERE report_id = ? ORDER BY order_index",
                new RowMapper<ReportOrder>() {
                    @Override
                    public ReportOrder mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportOrder row = new ReportOrder();
                        row.setT(rs.getLong("timestamp"));
                        row.setDate(rs.getString("trade_date"));
                        row.setSide(rs.getString("side"));
                        row.setPrice(getDecimal(rs, "price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        return row;
                    }
                }, reportId);
    }

    private List<ReportTrade> loadTrades(String reportId) {
        return jdbc.query(
                "SELECT buy_date, sell_date, buy_price, sell_price, quantity, profit, profit_rate, hold_days "
                        + "FROM backtest_trade WHERE report_id = ? ORDER BY trade_index",
                new RowMapper<ReportTrade>() {
                    @Override
                    public ReportTrade mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportTrade row = new ReportTrade();
                        row.setBuyDate(rs.getString("buy_date"));
                        row.setSellDate(rs.getString("sell_date"));
                        row.setBuyPrice(getDecimal(rs, "buy_price"));
                        row.setSellPrice(getDecimal(rs, "sell_price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        row.setProfit(getDecimal(rs, "profit"));
                        row.setProfitRate(getDecimal(rs, "profit_rate"));
                        row.setHoldDays(rs.getLong("hold_days"));
                        return row;
                    }
                }, reportId);
    }

    private static BigDecimal getDecimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer getInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
