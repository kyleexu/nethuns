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

    private static final String COLUMNS =
            "id, status, error, symbol, strategy, strategy_id, period, start_date, end_date, initial_balance, "
                    + "final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, win_count, "
                    + "loss_count, win_rate, max_drawdown_pct, fee_template_id, fee_template_name, fee_mode, fee_value, "
                    + "buy_pct, add_pct, sell_pct, max_position_pct, stop_loss_pct, take_profit_pct, trail_stop_pct, "
                    + "rsi_period, rsi_buy, rsi_sell, spec_json, created_at, updated_at";

    private final JdbcTemplate jdbc;

    public BacktestJobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(BacktestJob job) {
        jdbc.update(
                "INSERT INTO backtest_job (" + COLUMNS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                values(job));
    }

    public void update(BacktestJob job) {
        jdbc.update(
                "UPDATE backtest_job SET status=?, error=?, symbol=?, strategy=?, strategy_id=?, period=?, start_date=?, "
                        + "end_date=?, initial_balance=?, final_balance=?, return_pct=?, buy_hold_return_pct=?, fees=?, "
                        + "trade_count=?, order_count=?, win_count=?, loss_count=?, win_rate=?, max_drawdown_pct=?, "
                        + "fee_template_id=?, fee_template_name=?, fee_mode=?, fee_value=?, buy_pct=?, add_pct=?, "
                        + "sell_pct=?, max_position_pct=?, stop_loss_pct=?, take_profit_pct=?, trail_stop_pct=?, "
                        + "rsi_period=?, rsi_buy=?, rsi_sell=?, spec_json=?, updated_at=? WHERE id=?",
                job.getStatus(), job.getError(), job.getSymbol(), job.getStrategy(), job.getStrategyId(), job.getPeriod(),
                job.getStartDate(), job.getEndDate(), job.getInitialBalance(), job.getFinalBalance(), job.getReturnPct(),
                job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(), job.getOrderCount(), job.getWinCount(),
                job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(), job.getFeeTemplateId(),
                job.getFeeTemplateName(), job.getFeeMode(), job.getFeeValue(), job.getBuyPct(), job.getAddPct(),
                job.getSellPct(), job.getMaxPositionPct(), job.getStopLossPct(), job.getTakeProfitPct(),
                job.getTrailStopPct(), job.getRsiPeriod(), job.getRsiBuy(), job.getRsiSell(), job.getSpecJson(),
                job.getUpdatedAt(), job.getId());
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
            JobRequest.fill(job, request);
            long now = System.currentTimeMillis();
            job.setCreatedAt(now);
            job.setUpdatedAt(now);
            insert(job);
            return;
        }
        JobRequest.fill(existing, request);
        existing.setUpdatedAt(System.currentTimeMillis());
        update(existing);
    }

    public void applyResults(String id, com.gantenx.nethuns.report.ReportSummary summary) {
        jdbc.update(
                "UPDATE backtest_job SET status=?, strategy=COALESCE(?, strategy), strategy_id=COALESCE(?, strategy_id), "
                        + "period=COALESCE(?, period), start_date=COALESCE(?, start_date), end_date=COALESCE(?, end_date), "
                        + "initial_balance=?, final_balance=?, return_pct=?, buy_hold_return_pct=?, fees=?, trade_count=?, "
                        + "order_count=?, win_count=?, loss_count=?, win_rate=?, max_drawdown_pct=?, "
                        + "spec_json=COALESCE(?, spec_json), updated_at=? WHERE id=?",
                "SUCCEEDED", summary.getStrategy(), summary.getStrategyId(), summary.getPeriod(), summary.getStartDate(),
                summary.getEndDate(), summary.getInitialBalance(), summary.getFinalBalance(), summary.getReturnPct(),
                summary.getBuyHoldReturnPct(), summary.getFees(), summary.getTradeCount(), summary.getOrderCount(),
                summary.getWinCount(), summary.getLossCount(), summary.getWinRate(), summary.getMaxDrawdownPct(),
                summary.getSpecJson(), summary.getModifiedAt(), id);
    }

    public BacktestJob find(String id) {
        List<BacktestJob> rows = jdbc.query("SELECT * FROM backtest_job WHERE id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<BacktestJob> list() {
        return jdbc.query("SELECT * FROM backtest_job ORDER BY created_at DESC", mapper());
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM backtest_job WHERE id = ?", id);
    }

    private static Object[] values(BacktestJob job) {
        return new Object[] {job.getId(), job.getStatus(), job.getError(), job.getSymbol(), job.getStrategy(),
                job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(), job.getInitialBalance(),
                job.getFinalBalance(), job.getReturnPct(), job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(),
                job.getOrderCount(), job.getWinCount(), job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(),
                job.getFeeTemplateId(), job.getFeeTemplateName(), job.getFeeMode(), job.getFeeValue(), job.getBuyPct(),
                job.getAddPct(), job.getSellPct(), job.getMaxPositionPct(), job.getStopLossPct(), job.getTakeProfitPct(),
                job.getTrailStopPct(), job.getRsiPeriod(), job.getRsiBuy(), job.getRsiSell(), job.getSpecJson(),
                job.getCreatedAt(), job.getUpdatedAt()};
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
                job.setFeeTemplateName(rs.getString("fee_template_name"));
                job.setFeeMode(rs.getString("fee_mode"));
                job.setFeeValue(decimal(rs, "fee_value"));
                job.setBuyPct(decimal(rs, "buy_pct"));
                job.setAddPct(decimal(rs, "add_pct"));
                job.setSellPct(decimal(rs, "sell_pct"));
                job.setMaxPositionPct(decimal(rs, "max_position_pct"));
                job.setStopLossPct(decimal(rs, "stop_loss_pct"));
                job.setTakeProfitPct(decimal(rs, "take_profit_pct"));
                job.setTrailStopPct(decimal(rs, "trail_stop_pct"));
                job.setRsiPeriod(integer(rs, "rsi_period"));
                job.setRsiBuy(decimal(rs, "rsi_buy"));
                job.setRsiSell(decimal(rs, "rsi_sell"));
                job.setSpecJson(rs.getString("spec_json"));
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
