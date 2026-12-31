package com.gantenx.nethuns.report;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DateUtils;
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
    public void save(ReportSummary summary, List<ReportOrder> orders, List<ReportTrade> trades) {
        long now = summary.getModifiedAt() > 0 ? summary.getModifiedAt() : System.currentTimeMillis();
        jdbc.update(
                "INSERT INTO backtest_job (id, status, symbol, strategy, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, "
                        + "win_count, loss_count, win_rate, max_drawdown_pct, spec_json, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "status='SUCCEEDED', symbol=excluded.symbol, strategy=excluded.strategy, "
                        + "strategy_id=excluded.strategy_id, period=excluded.period, start_date=excluded.start_date, "
                        + "end_date=excluded.end_date, initial_balance=excluded.initial_balance, "
                        + "final_balance=excluded.final_balance, return_pct=excluded.return_pct, "
                        + "buy_hold_return_pct=excluded.buy_hold_return_pct, fees=excluded.fees, "
                        + "trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "win_count=excluded.win_count, loss_count=excluded.loss_count, win_rate=excluded.win_rate, "
                        + "max_drawdown_pct=excluded.max_drawdown_pct, "
                        + "spec_json=COALESCE(excluded.spec_json, backtest_job.spec_json), "
                        + "updated_at=excluded.updated_at",
                summary.getId(), "SUCCEEDED", summary.getSymbol(), summary.getStrategy(), summary.getStrategyId(),
                summary.getPeriod(), summary.getStartDate(), summary.getEndDate(), summary.getInitialBalance(),
                summary.getFinalBalance(), summary.getReturnPct(), summary.getBuyHoldReturnPct(), summary.getFees(),
                summary.getTradeCount(), summary.getOrderCount(), summary.getWinCount(), summary.getLossCount(),
                summary.getWinRate(), summary.getMaxDrawdownPct(), summary.getSpecJson(), now, now);
        replaceOrders(summary.getId(), orders);
        replaceTrades(summary.getId(), trades);
    }

    private static final String SELECT =
            "SELECT id, symbol, strategy, strategy_id, period, start_date, end_date, initial_balance, "
                    + "final_balance, return_pct, buy_hold_return_pct, trade_count, order_count, updated_at, "
                    + "spec_json, fees, win_count, loss_count, win_rate, max_drawdown_pct FROM backtest_job "
                    + "WHERE status = 'SUCCEEDED'";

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
            summary.setModifiedAt(rs.getLong("updated_at"));
            summary.setSpecJson(rs.getString("spec_json"));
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
        return jdbc.query(SELECT + " ORDER BY updated_at DESC", MAPPER);
    }

    @Override
    public ReportSummary find(String id) {
        List<ReportSummary> rows = jdbc.query(SELECT + " AND id = ?", MAPPER, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public void delete(String id) {
        jdbc.update("DELETE FROM backtest_trade WHERE job_id = ?", id);
        jdbc.update("DELETE FROM backtest_order WHERE job_id = ?", id);
        jdbc.update("DELETE FROM backtest_job WHERE id = ?", id);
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

    private void replaceOrders(String jobId, List<ReportOrder> orders) {
        jdbc.update("DELETE FROM backtest_order WHERE job_id = ?", jobId);
        if (orders == null) {
            return;
        }
        for (int i = 0; i < orders.size(); i++) {
            ReportOrder order = orders.get(i);
            jdbc.update(
                    "INSERT INTO backtest_order (job_id, order_id, timestamp, side, price, quantity) VALUES (?,?,?,?,?,?)",
                    jobId, i + 1L, order.getT(), order.getSide(), order.getPrice(), order.getQuantity());
        }
    }

    private void replaceTrades(String jobId, List<ReportTrade> trades) {
        jdbc.update("DELETE FROM backtest_trade WHERE job_id = ?", jobId);
        if (trades == null) {
            return;
        }
        for (int i = 0; i < trades.size(); i++) {
            ReportTrade trade = trades.get(i);
            jdbc.update(
                    "INSERT INTO backtest_trade (job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    jobId, i + 1L, trade.getBuyTime(), trade.getSellTime(), trade.getBuyDate(), trade.getSellDate(),
                    trade.getBuyPrice(), trade.getSellPrice(), trade.getQuantity(), trade.getProfit(),
                    trade.getProfitRate(), trade.getHoldDays());
        }
    }

    private List<ReportOrder> loadOrders(String jobId) {
        return jdbc.query(
                "SELECT timestamp, side, price, quantity FROM backtest_order WHERE job_id = ? ORDER BY order_id",
                new RowMapper<ReportOrder>() {
                    @Override
                    public ReportOrder mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportOrder row = new ReportOrder();
                        row.setT(rs.getLong("timestamp"));
                        row.setDate(DateUtils.getDate(row.getT()));
                        row.setSide(rs.getString("side"));
                        row.setPrice(getDecimal(rs, "price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        return row;
                    }
                }, jobId);
    }

    private List<ReportTrade> loadTrades(String jobId) {
        return jdbc.query(
                "SELECT buy_date, sell_date, buy_price, sell_price, quantity, profit, profit_rate, hold_days "
                        + "FROM backtest_trade WHERE job_id = ? ORDER BY trade_id",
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
                }, jobId);
    }

    static BigDecimal getDecimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer getInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
