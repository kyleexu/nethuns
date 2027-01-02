package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;

/**
 * 回测、仿真、实盘共用的任务、订单、成交读写。
 */
@Repository
public class JobRepository {

    private static final String SELECT =
            "SELECT j.*, s.name AS strategy FROM job j LEFT JOIN strategy s ON s.id = j.strategy_id";

    private final JdbcTemplate jdbc;
    private final JobOrderStore fills;

    public JobRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.fills = new JobOrderStore(jdbc);
    }

    public void insert(Job job) {
        jdbc.update(
                "INSERT INTO job (id, type, status, error, symbol, strategy_id, period, start_date, end_date, "
                        + "poll_seconds, initial_balance, balance, quantity, last_price, last_timestamp, final_balance, "
                        + "return_pct, buy_hold_return_pct, fees, trade_count, order_count, win_count, loss_count, "
                        + "win_rate, max_drawdown_pct, fee_template_id, created_at, updated_at, ended_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                job.getId(), name(job.getType()), name(job.getStatus()), job.getError(), job.getSymbol(),
                job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(), job.getPollSeconds(),
                job.getInitialBalance(), job.getBalance(), job.getQuantity(), job.getLastPrice(), job.getLastTimestamp(),
                job.getFinalBalance(), job.getReturnPct(), job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(),
                job.getOrderCount(), job.getWinCount(), job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(),
                job.getFeeTemplateId(), job.getCreatedAt(), job.getUpdatedAt(), job.getEndedAt());
    }

    public void updateStatus(Job job) {
        jdbc.update("UPDATE job SET status=?, error=?, updated_at=? WHERE id=? AND type=?", name(job.getStatus()),
                job.getError(), job.getUpdatedAt(), job.getId(), TradeMode.BACKTEST.name());
    }

    public void updateBacktestJob(String id, Job job) {
        jdbc.update(
                "UPDATE job SET symbol=?, strategy_id=?, period=?, start_date=?, end_date=?, initial_balance=?, "
                        + "fee_template_id=?, updated_at=? WHERE id=? AND type=?",
                job.getSymbol(), job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(),
                job.getInitialBalance(), job.getFeeTemplateId(), System.currentTimeMillis(), id,
                TradeMode.BACKTEST.name());
    }

    public void applyBacktestResults(String id, Job job) {
        jdbc.update(
                "UPDATE job SET status=?, strategy_id=COALESCE(?, strategy_id), period=COALESCE(?, period), "
                        + "start_date=COALESCE(?, start_date), end_date=COALESCE(?, end_date), initial_balance=?, "
                        + "final_balance=?, return_pct=?, buy_hold_return_pct=?, fees=?, trade_count=?, order_count=?, "
                        + "win_count=?, loss_count=?, win_rate=?, max_drawdown_pct=?, updated_at=? WHERE id=? AND type=?",
                JobStatus.SUCCEEDED.name(), job.getStrategyId(), job.getPeriod(), job.getStartDate(), job.getEndDate(),
                job.getInitialBalance(), job.getFinalBalance(), job.getReturnPct(), job.getBuyHoldReturnPct(),
                job.getFees(), job.getTradeCount(), job.getOrderCount(), job.getWinCount(), job.getLossCount(),
                job.getWinRate(), job.getMaxDrawdownPct(), job.getUpdatedAt(), id, TradeMode.BACKTEST.name());
    }

    public void saveReport(Job job) {
        jdbc.update(
                "INSERT INTO job (id, type, status, symbol, strategy_id, period, start_date, end_date, "
                        + "initial_balance, final_balance, return_pct, buy_hold_return_pct, fees, trade_count, order_count, "
                        + "win_count, loss_count, win_rate, max_drawdown_pct, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET "
                        + "type=excluded.type, status='" + JobStatus.SUCCEEDED.name()
                        + "', symbol=excluded.symbol, strategy_id=excluded.strategy_id, "
                        + "period=excluded.period, start_date=excluded.start_date, end_date=excluded.end_date, "
                        + "initial_balance=excluded.initial_balance, final_balance=excluded.final_balance, "
                        + "return_pct=excluded.return_pct, buy_hold_return_pct=excluded.buy_hold_return_pct, "
                        + "fees=excluded.fees, trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "win_count=excluded.win_count, loss_count=excluded.loss_count, win_rate=excluded.win_rate, "
                        + "max_drawdown_pct=excluded.max_drawdown_pct, updated_at=excluded.updated_at",
                job.getId(), TradeMode.BACKTEST.name(), JobStatus.SUCCEEDED.name(), job.getSymbol(), job.getStrategyId(),
                job.getPeriod(), job.getStartDate(), job.getEndDate(), job.getInitialBalance(), job.getFinalBalance(),
                job.getReturnPct(), job.getBuyHoldReturnPct(), job.getFees(), job.getTradeCount(), job.getOrderCount(),
                job.getWinCount(), job.getLossCount(), job.getWinRate(), job.getMaxDrawdownPct(), job.getCreatedAt(),
                job.getUpdatedAt());
    }

    public void savePaperSnapshot(Job job, List<Order> orders, List<Trade> trades) {
        long now = System.currentTimeMillis();
        job.setType(TradeMode.PAPER);
        job.setUpdatedAt(now);
        if (job.getCreatedAt() == 0L) {
            job.setCreatedAt(now);
        }
        job.setEndedAt(job.getStatus() == JobStatus.STOPPED ? Long.valueOf(now) : null);
        savePaper(job);
        replaceLedgerOrders(job.getId(), orders);
        replaceTrades(job.getId(), tradeRows(trades));
    }

    public void savePaper(Job job) {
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
                job.getId(), TradeMode.PAPER.name(), name(job.getStatus()), job.getSymbol(), job.getStrategyId(),
                job.getPeriod() == null || job.getPeriod().trim().isEmpty() ? "1d" : job.getPeriod(), job.getPollSeconds(),
                job.getInitialBalance(), job.getBalance(), job.getQuantity(), job.getLastPrice(), job.getLastTimestamp(),
                job.getFees(), job.getReturnPct(), job.getTradeCount(), job.getOrderCount(), job.getFeeTemplateId(),
                job.getCreatedAt(), job.getUpdatedAt(), job.getEndedAt());
    }

    public Job find(String id) {
        List<Job> rows = jdbc.query(SELECT + " WHERE j.id = ?", mapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Job find(String id, TradeMode type) {
        List<Job> rows = jdbc.query(SELECT + " WHERE j.id = ? AND j.type = ?", mapper(), id, name(type));
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Job> list(TradeMode type) {
        List<Job> rows = jdbc.query(SELECT + " WHERE j.type = ? ORDER BY j.created_at DESC, j.updated_at DESC", mapper(),
                name(type));
        if (type == TradeMode.PAPER) {
            for (Job job : rows) {
                fillPaperRelated(job);
            }
        }
        return rows;
    }

    public Job loadPaper(String id) {
        Job job = find(id, TradeMode.PAPER);
        if (job == null) {
            return null;
        }
        fillPaperRelated(job);
        job.setOrders(loadOrders(id));
        job.setTrades(loadTrades(id, true));
        job.setPositions(JobPositions.open(job.getOrders()));
        return job;
    }

    public List<Job> listSucceededBacktests() {
        return jdbc.query(
                SELECT + " WHERE j.type = ? AND j.status = ? ORDER BY j.updated_at DESC", mapper(),
                TradeMode.BACKTEST.name(), JobStatus.SUCCEEDED.name());
    }

    public Job findSucceededBacktest(String id) {
        List<Job> rows = jdbc.query(SELECT + " WHERE j.id = ? AND j.type = ? AND j.status = ?", mapper(), id,
                TradeMode.BACKTEST.name(), JobStatus.SUCCEEDED.name());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void deleteJob(String id) {
        jdbc.update("DELETE FROM job WHERE id = ?", id);
    }

    public void delete(String id) {
        fills.delete(id);
        deleteJob(id);
    }

    public void delete(String id, TradeMode type) {
        fills.delete(id);
        jdbc.update("DELETE FROM job WHERE id = ? AND type = ?", id, name(type));
    }

    public void replaceLedgerOrders(String jobId, List<Order> orders) {
        fills.replaceLedgerOrders(jobId, orders);
    }

    public void replaceReportOrders(String jobId, List<ReportOrder> orders) {
        fills.replaceReportOrders(jobId, orders);
    }

    public void replaceTrades(String jobId, List<ReportTrade> trades) {
        fills.replaceTrades(jobId, trades);
    }

    public List<JobOrder> loadOrders(String jobId) {
        return fills.loadOrders(jobId);
    }

    public List<ReportOrder> loadReportOrders(String jobId) {
        return fills.loadReportOrders(jobId);
    }

    public List<ReportTrade> loadTrades(String jobId, boolean includeTimes) {
        return fills.loadTrades(jobId, includeTimes);
    }

    public void markPaperStopped() {
        long now = System.currentTimeMillis();
        jdbc.update(
                "UPDATE job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE type = ? AND status = ?",
                JobStatus.STOPPED.name(), now, now, TradeMode.PAPER.name(), JobStatus.RUNNING.name());
    }

    public void markPaperStopped(String id) {
        long now = System.currentTimeMillis();
        jdbc.update(
                "UPDATE job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE id = ? AND type = ?",
                JobStatus.STOPPED.name(), now, now, id, TradeMode.PAPER.name());
    }

    public void updateSymbol(String from, String to) {
        jdbc.update("UPDATE job SET symbol = ? WHERE symbol = ?", to, from);
    }

    private void fillPaperRelated(Job job) {
        if (job.getPeriod() == null || job.getPeriod().trim().isEmpty()) {
            job.setPeriod("1d");
        }
        if (job.getPollSeconds() == null) {
            job.setPollSeconds(Long.valueOf(0L));
        }
        if (job.getLastTimestamp() == null) {
            job.setLastTimestamp(Long.valueOf(0L));
        }
        BigDecimal initialBalance = job.getInitialBalance();
        if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
            job.setInitialBalance(FeeTemplateService.DEFAULT_INITIAL_BALANCE);
        }
        if (job.getFeeTemplateId() == null || job.getFeeTemplateId().trim().isEmpty()) {
            return;
        }
        List<FeeTemplate> fees = jdbc.query("SELECT name, fee_mode, fee_value FROM fee_template WHERE id = ?",
                new RowMapper<FeeTemplate>() {
                    @Override
                    public FeeTemplate mapRow(ResultSet rs, int rowNum) throws SQLException {
                        FeeTemplate fee = new FeeTemplate();
                        fee.setName(rs.getString("name"));
                        fee.setFeeMode(rs.getString("fee_mode"));
                        fee.setFeeValue(decimal(rs, "fee_value"));
                        return fee;
                    }
                }, job.getFeeTemplateId().trim());
        if (!fees.isEmpty()) {
            job.setFeeTemplateName(fees.get(0).getName());
            job.setFeeMode(fees.get(0).getFeeMode());
            job.setFeeValue(fees.get(0).getFeeValue());
        }
    }

    private static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    private static RowMapper<Job> mapper() {
        return new RowMapper<Job>() {
            @Override
            public Job mapRow(ResultSet rs, int rowNum) throws SQLException {
                Job job = new Job();
                job.setId(rs.getString("id"));
                job.setType(parseType(rs.getString("type")));
                job.setStatus(parseStatus(rs.getString("status")));
                job.setError(rs.getString("error"));
                job.setSymbol(rs.getString("symbol"));
                job.setStrategy(rs.getString("strategy"));
                job.setStrategyId(rs.getString("strategy_id"));
                job.setPeriod(rs.getString("period"));
                job.setStartDate(rs.getString("start_date"));
                job.setEndDate(rs.getString("end_date"));
                job.setPollSeconds(longValue(rs, "poll_seconds"));
                job.setInitialBalance(decimal(rs, "initial_balance"));
                job.setBalance(decimal(rs, "balance"));
                job.setQuantity(decimal(rs, "quantity"));
                job.setLastPrice(decimal(rs, "last_price"));
                job.setLastTimestamp(longValue(rs, "last_timestamp"));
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
                job.setEndedAt(longValue(rs, "ended_at"));
                return job;
            }
        };
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static TradeMode parseType(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : TradeMode.valueOf(raw);
    }

    private static JobStatus parseStatus(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : JobStatus.valueOf(raw);
    }

    private static BigDecimal decimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    private static Long longValue(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : Long.valueOf(value);
    }
}
