package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class BacktestJobRepository {

    private static final String SELECT =
            "SELECT j.id, j.status, j.error, j.symbol, s.name AS strategy, j.strategy_id, j.period, j.start_date, "
                    + "j.end_date, j.initial_balance, j.final_balance, j.return_pct, j.buy_hold_return_pct, j.fees, "
                    + "j.trade_count, j.order_count, j.win_count, j.loss_count, j.win_rate, j.max_drawdown_pct, "
                    + "j.fee_template_id, j.created_at, j.updated_at FROM backtest_job j "
                    + "LEFT JOIN strategy s ON s.id = j.strategy_id";

    private final JdbcTemplate jdbc;

    public BacktestJobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(BacktestJob job) {
        jdbc.update(
                "INSERT INTO backtest_job (id, status, error, symbol, strategy_id, period, start_date, end_date, "
                        + "initial_balance, fee_template_id, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                job.getId(), job.getStatus(), job.getError(), job.getSymbol(), job.getStrategyId(), job.getPeriod(),
                job.getStartDate(), job.getEndDate(), job.getInitialBalance(), job.getFeeTemplateId(), job.getCreatedAt(),
                job.getUpdatedAt());
    }

    public void updateStatus(BacktestJob job) {
        jdbc.update("UPDATE backtest_job SET status=?, error=?, updated_at=? WHERE id=?", job.getStatus(), job.getError(),
                job.getUpdatedAt(), job.getId());
    }

    public void ensureRequest(String id, BacktestRequest request) {
        BacktestJob existing = find(id);
        if (existing == null) {
            BacktestJob job = new BacktestJob();
            job.setId(id);
            job.setStatus("SUCCEEDED");
            fillRun(job, request);
            long now = System.currentTimeMillis();
            job.setCreatedAt(now);
            job.setUpdatedAt(now);
            insert(job);
            return;
        }
        jdbc.update(
                "UPDATE backtest_job SET symbol=?, strategy_id=?, period=?, start_date=?, end_date=?, initial_balance=?, "
                        + "fee_template_id=?, updated_at=? WHERE id=?",
                request.getSymbol(), request.getStrategyId(), request.getPeriod(), request.getStartDate(),
                request.getEndDate(), request.getInitialBalance(), request.getFeeTemplateId(),
                System.currentTimeMillis(), id);
    }

    public void applyResults(String id, com.gantenx.nethuns.report.ReportSummary summary) {
        jdbc.update(
                "UPDATE backtest_job SET status=?, strategy_id=COALESCE(?, strategy_id), period=COALESCE(?, period), "
                        + "start_date=COALESCE(?, start_date), end_date=COALESCE(?, end_date), initial_balance=?, "
                        + "final_balance=?, return_pct=?, buy_hold_return_pct=?, fees=?, trade_count=?, order_count=?, "
                        + "win_count=?, loss_count=?, win_rate=?, max_drawdown_pct=?, updated_at=? WHERE id=?",
                "SUCCEEDED", summary.getStrategyId(), summary.getPeriod(), summary.getStartDate(), summary.getEndDate(),
                summary.getInitialBalance(), summary.getFinalBalance(), summary.getReturnPct(),
                summary.getBuyHoldReturnPct(), summary.getFees(), summary.getTradeCount(), summary.getOrderCount(),
                summary.getWinCount(), summary.getLossCount(), summary.getWinRate(), summary.getMaxDrawdownPct(),
                summary.getModifiedAt(), id);
    }

    public BacktestJob find(String id) {
        List<BacktestJob> rows = jdbc.query(SELECT + " WHERE j.id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<BacktestJob> list() {
        return jdbc.query(SELECT + " ORDER BY j.created_at DESC", mapper());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM backtest_job WHERE id = ?", id);
    }

    static void fillRun(BacktestJob job, BacktestRequest request) {
        if (job == null || request == null) {
            return;
        }
        job.setSymbol(request.getSymbol());
        job.setStrategyId(request.getStrategyId());
        job.setStrategy(request.getStrategyName() == null ? request.getStrategy() : request.getStrategyName());
        job.setPeriod(request.getPeriod());
        job.setStartDate(request.getStartDate());
        job.setEndDate(request.getEndDate());
        job.setInitialBalance(request.getInitialBalance());
        job.setFeeTemplateId(request.getFeeTemplateId());
    }

    private static RowMapper<BacktestJob> mapper() {
        return new RowMapper<BacktestJob>() {
            @Override
            public BacktestJob mapRow(ResultSet rs, int rowNum) throws SQLException {
                BacktestJob job = new BacktestJob();
                job.setId(rs.getString("id"));
                job.setStatus(rs.getString("status"));
                job.setError(rs.getString("error"));
                job.setSymbol(rs.getString("symbol"));
                job.setStrategy(rs.getString("strategy"));
                job.setStrategyId(rs.getString("strategy_id"));
                job.setPeriod(rs.getString("period"));
                job.setStartDate(rs.getString("start_date"));
                job.setEndDate(rs.getString("end_date"));
                job.setInitialBalance(decimal(rs, "initial_balance"));
                job.setFinalBalance(decimal(rs, "final_balance"));
                job.setReturnPct(decimal(rs, "return_pct"));
                job.setBuyHoldReturnPct(decimal(rs, "buy_hold_return_pct"));
                job.setFees(decimal(rs, "fees"));
                job.setTradeCount(integer(rs, "trade_count"));
                job.setOrderCount(integer(rs, "order_count"));
                job.setWinCount(integer(rs, "win_count"));
                job.setLossCount(integer(rs, "loss_count"));
                job.setWinRate(decimal(rs, "win_rate"));
                job.setMaxDrawdownPct(decimal(rs, "max_drawdown_pct"));
                job.setFeeTemplateId(rs.getString("fee_template_id"));
                job.setCreatedAt(rs.getLong("created_at"));
                job.setUpdatedAt(rs.getLong("updated_at"));
                return job;
            }
        };
    }

    private static BigDecimal decimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
