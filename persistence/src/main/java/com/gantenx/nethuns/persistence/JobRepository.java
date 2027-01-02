package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `job` 表查询。 */
@Repository
public class JobRepository {

    private static final String SELECT =
            "SELECT j.*, s.name AS strategy FROM job j LEFT JOIN strategy s ON s.id = j.strategy_id";

    private final JdbcTemplate jdbc;

    public JobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(JobRow job) {
        jdbc.update(
                "INSERT INTO job (id, type, status, error, symbol, strategy_id, period, start_date, end_date, "
                        + "poll_seconds, initial_balance, balance, quantity, last_price, last_timestamp, final_balance, "
                        + "return_pct, buy_hold_return_pct, fees, trade_count, order_count, win_count, loss_count, "
                        + "win_rate, max_drawdown_pct, fee_template_id, created_at, updated_at, ended_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                job.getId(), job.getType(), job.getStatus(), job.getError(), job.getSymbol(), job.getStrategyId(),
                job.getPeriod(), job.getStartDate(), job.getEndDate(), job.getPollSeconds(), job.getInitialBalance(),
                job.getBalance(), job.getQuantity(), job.getLastPrice(), job.getLastTimestamp(), job.getFinalBalance(),
                job.getReturnPct(), job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(), job.getOrderCount(),
                job.getWinCount(), job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(), job.getFeeTemplateId(),
                job.getCreatedAt(), job.getUpdatedAt(), job.getEndedAt());
    }

    public void updateStatus(JobRow job, String type) {
        jdbc.update("UPDATE job SET status=?, error=?, updated_at=? WHERE id=? AND type=?", job.getStatus(),
                job.getError(), job.getUpdatedAt(), job.getId(), type);
    }

    public void updateBacktest(String id, JobRow job) {
        jdbc.update(
                "UPDATE job SET symbol=?, strategy_id=?, period=?, start_date=?, end_date=?, initial_balance=?, "
                        + "fee_template_id=?, updated_at=? WHERE id=? AND type=?",
                job.getSymbol(), job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(),
                job.getInitialBalance(), job.getFeeTemplateId(), System.currentTimeMillis(), id, "BACKTEST");
    }

    public void applyBacktestResults(String id, JobRow job) {
        jdbc.update(
                "UPDATE job SET status=?, strategy_id=COALESCE(?, strategy_id), period=COALESCE(?, period), "
                        + "start_date=COALESCE(?, start_date), end_date=COALESCE(?, end_date), initial_balance=?, "
                        + "final_balance=?, return_pct=?, buy_hold_return_pct=?, fees=?, trade_count=?, order_count=?, "
                        + "win_count=?, loss_count=?, win_rate=?, max_drawdown_pct=?, updated_at=? WHERE id=? AND type=?",
                "SUCCEEDED", job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(),
                job.getInitialBalance(), job.getFinalBalance(), job.getReturnPct(), job.getBuyHoldReturnPct(),
                job.getFees(), job.getTradeCount(), job.getOrderCount(), job.getWinCount(), job.getLossCount(),
                job.getWinRate(), job.getMaxDrawdownPct(), job.getUpdatedAt(), id, "BACKTEST");
    }

    public void saveReport(JobRow job) {
        jdbc.update(
                "INSERT INTO job (id, type, status, symbol, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, "
                        + "win_count, loss_count, win_rate, max_drawdown_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "type=excluded.type, status='SUCCEEDED', symbol=excluded.symbol, strategy_id=excluded.strategy_id, "
                        + "period=excluded.period, start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, buy_hold_return_pct=excluded.buy_hold_return_pct, "
                        + "fees=excluded.fees, trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "win_count=excluded.win_count, loss_count=excluded.loss_count, win_rate=excluded.win_rate, "
                        + "max_drawdown_pct=excluded.max_drawdown_pct, updated_at=excluded.updated_at",
                job.getId(), "BACKTEST", "SUCCEEDED", job.getSymbol(), job.getStrategyId(), job.getPeriod(),
                job.getStartDate(), job.getEndDate(), job.getInitialBalance(), job.getFinalBalance(), job.getReturnPct(),
                job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(), job.getOrderCount(), job.getWinCount(),
                job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(), job.getCreatedAt(), job.getUpdatedAt());
    }

    public void savePaper(JobRow job) {
        jdbc.update(
                "INSERT INTO job (id, type, status, symbol, strategy_id, period, poll_seconds, initial_balance, "
                        + "balance, quantity, last_price, last_timestamp, fees, return_pct, trade_count, order_count, "
                        + "fee_template_id, created_at, updated_at, ended_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                        + "ON CONFLICT (id) DO UPDATE SET type=excluded.type, status=excluded.status, symbol=excluded.symbol, "
                        + "strategy_id=excluded.strategy_id, period=excluded.period, poll_seconds=excluded.poll_seconds, "
                        + "initial_balance=excluded.initial_balance, balance=excluded.balance, quantity=excluded.quantity, "
                        + "last_price=excluded.last_price, last_timestamp=excluded.last_timestamp, fees=excluded.fees, "
                        + "return_pct=excluded.return_pct, trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "fee_template_id=excluded.fee_template_id, created_at=excluded.created_at, "
                        + "updated_at=excluded.updated_at, "
                        + "ended_at=CASE WHEN excluded.status = 'STOPPED' THEN COALESCE(job.ended_at, excluded.ended_at) "
                        + "ELSE NULL END",
                job.getId(), "PAPER", job.getStatus(), job.getSymbol(), job.getStrategyId(),
                job.getPeriod() == null || job.getPeriod().trim().isEmpty() ? "1d" : job.getPeriod(), job.getPollSeconds(),
                job.getInitialBalance(), job.getBalance(), job.getQuantity(), job.getLastPrice(), job.getLastTimestamp(),
                job.getFees(), job.getReturnPct(), job.getTradeCount(), job.getOrderCount(), job.getFeeTemplateId(),
                job.getCreatedAt(), job.getUpdatedAt(), job.getEndedAt());
    }

    public JobRow find(String id) {
        List<JobRow> rows = jdbc.query(SELECT + " WHERE j.id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public JobRow find(String id, String type) {
        List<JobRow> rows = jdbc.query(SELECT + " WHERE j.id = ? AND j.type = ?", mapper(), id, type);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<JobRow> list(String type) {
        return jdbc.query(SELECT + " WHERE j.type = ? ORDER BY j.created_at DESC, j.updated_at DESC", mapper(), type);
    }

    public List<JobRow> listSucceededBacktests() {
        return jdbc.query(SELECT + " WHERE j.type = ? AND j.status = ? ORDER BY j.updated_at DESC", mapper(), "BACKTEST",
                "SUCCEEDED");
    }

    public JobRow findSucceededBacktest(String id) {
        List<JobRow> rows = jdbc.query(SELECT + " WHERE j.id = ? AND j.type = ? AND j.status = ?", mapper(), id,
                "BACKTEST", "SUCCEEDED");
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM job WHERE id = ?", id);
    }

    public void delete(String id, String type) {
        jdbc.update("DELETE FROM job WHERE id = ? AND type = ?", id, type);
    }

    public void markPaperStopped() {
        long now = System.currentTimeMillis();
        jdbc.update(
                "UPDATE job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE type = ? AND status = ?",
                "STOPPED", now, now, "PAPER", "RUNNING");
    }

    public void markPaperStopped(String id) {
        long now = System.currentTimeMillis();
        jdbc.update(
                "UPDATE job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE id = ? AND type = ?",
                "STOPPED", now, now, id, "PAPER");
    }

    public void updateSymbol(String from, String to) {
        jdbc.update("UPDATE job SET symbol = ? WHERE symbol = ?", to, from);
    }

    private static RowMapper<JobRow> mapper() {
        return new RowMapper<JobRow>() {
            @Override
            public JobRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                JobRow job = new JobRow();
                job.setId(rs.getString("id"));
                job.setType(rs.getString("type"));
                job.setStatus(rs.getString("status"));
                job.setError(rs.getString("error"));
                job.setSymbol(rs.getString("symbol"));
                job.setStrategyName(rs.getString("strategy"));
                job.setStrategyId(rs.getString("strategy_id"));
                job.setPeriod(rs.getString("period"));
                job.setStartDate(rs.getString("start_date"));
                job.setEndDate(rs.getString("end_date"));
                job.setPollSeconds(Columns.longValue(rs, "poll_seconds"));
                job.setInitialBalance(Columns.decimal(rs, "initial_balance"));
                job.setBalance(Columns.decimal(rs, "balance"));
                job.setQuantity(Columns.decimal(rs, "quantity"));
                job.setLastPrice(Columns.decimal(rs, "last_price"));
                job.setLastTimestamp(Columns.longValue(rs, "last_timestamp"));
                job.setFinalBalance(Columns.decimal(rs, "final_balance"));
                job.setReturnPct(Columns.decimal(rs, "return_pct"));
                job.setBuyHoldReturnPct(Columns.decimal(rs, "buy_hold_return_pct"));
                job.setFees(Columns.decimal(rs, "fees"));
                job.setTradeCount(Columns.integer(rs, "trade_count"));
                job.setOrderCount(Columns.integer(rs, "order_count"));
                job.setWinCount(Columns.integer(rs, "win_count"));
                job.setLossCount(Columns.integer(rs, "loss_count"));
                job.setWinRate(Columns.decimal(rs, "win_rate"));
                job.setMaxDrawdownPct(Columns.decimal(rs, "max_drawdown_pct"));
                job.setFeeTemplateId(rs.getString("fee_template_id"));
                job.setCreatedAt(rs.getLong("created_at"));
                job.setUpdatedAt(rs.getLong("updated_at"));
                job.setEndedAt(Columns.longValue(rs, "ended_at"));
                return job;
            }
        };
    }
}
