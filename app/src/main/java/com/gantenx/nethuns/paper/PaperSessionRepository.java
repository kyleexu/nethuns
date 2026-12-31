package com.gantenx.nethuns.paper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.fee.FeeTemplateService;

@Repository
public class PaperSessionRepository {

    private final JdbcTemplate jdbc;

    public PaperSessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void saveSnapshot(PaperSession session, List<Order> orders, List<Trade> trades) {
        long now = System.currentTimeMillis();
        Long endedAt = "STOPPED".equals(session.getStatus()) ? Long.valueOf(now) : null;
        jdbc.update(
                "INSERT INTO paper_job (id, status, symbol, strategy, strategy_id, period, poll_seconds, initial_balance, "
                        + "balance, quantity, last_price, last_timestamp, fees, return_pct, trade_count, order_count, "
                        + "fee_template_id, fee_template_name, fee_mode, fee_value, buy_pct, add_pct, sell_pct, "
                        + "max_position_pct, stop_loss_pct, take_profit_pct, trail_stop_pct, spec_json, started_at, "
                        + "updated_at, ended_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                        + "ON CONFLICT (id) DO UPDATE SET status=excluded.status, symbol=excluded.symbol, "
                        + "strategy=excluded.strategy, strategy_id=excluded.strategy_id, period=excluded.period, "
                        + "poll_seconds=excluded.poll_seconds, initial_balance=excluded.initial_balance, "
                        + "balance=excluded.balance, quantity=excluded.quantity, last_price=excluded.last_price, "
                        + "last_timestamp=excluded.last_timestamp, fees=excluded.fees, return_pct=excluded.return_pct, "
                        + "trade_count=excluded.trade_count, order_count=excluded.order_count, "
                        + "fee_template_id=excluded.fee_template_id, fee_template_name=excluded.fee_template_name, "
                        + "fee_mode=excluded.fee_mode, fee_value=excluded.fee_value, buy_pct=excluded.buy_pct, "
                        + "add_pct=excluded.add_pct, sell_pct=excluded.sell_pct, max_position_pct=excluded.max_position_pct, "
                        + "stop_loss_pct=excluded.stop_loss_pct, take_profit_pct=excluded.take_profit_pct, "
                        + "trail_stop_pct=excluded.trail_stop_pct, spec_json=excluded.spec_json, "
                        + "started_at=excluded.started_at, updated_at=excluded.updated_at, "
                        + "ended_at=CASE WHEN excluded.status = 'STOPPED' THEN COALESCE(paper_job.ended_at, excluded.ended_at) "
                        + "ELSE NULL END",
                session.getId(), session.getStatus(), session.getSymbol(), session.getStrategy(), session.getStrategyId(),
                session.getPeriod() == null || session.getPeriod().trim().isEmpty() ? "1d" : session.getPeriod(),
                session.getPollSeconds(), session.getInitialBalance(), session.getBalance(), session.getQuantity(),
                session.getLastPrice(), session.getLastTimestamp(), session.getFees(), session.getReturnPct(),
                session.getTradeCount(), session.getOrderCount(), session.getFeeTemplateId(), session.getFeeTemplateName(),
                session.getFeeMode(), session.getFeeValue(), session.getBuyPct(), session.getAddPct(), session.getSellPct(),
                session.getMaxPositionPct(), session.getStopLossPct(), session.getTakeProfitPct(), session.getTrailStopPct(),
                session.getSpecJson(), session.getStartedAt(), now, endedAt);
        jdbc.update("DELETE FROM paper_order WHERE job_id = ?", session.getId());
        jdbc.update("DELETE FROM paper_trade WHERE job_id = ?", session.getId());
        if (orders != null) {
            for (Order order : orders) {
                jdbc.update(
                        "INSERT INTO paper_order (job_id, order_id, timestamp, side, price, quantity) VALUES (?,?,?,?,?,?)",
                        session.getId(), order.getOrderId(), order.getTimestamp(), order.getType().name(), order.getPrice(),
                        order.getQuantity());
            }
        }
        List<ReportTrade> rows = tradeRows(trades);
        for (int i = 0; i < rows.size(); i++) {
            ReportTrade trade = rows.get(i);
            jdbc.update(
                    "INSERT INTO paper_trade (job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    session.getId(), i + 1L, trade.getBuyTime(), trade.getSellTime(), trade.getBuyDate(),
                    trade.getSellDate(), trade.getBuyPrice(), trade.getSellPrice(), trade.getQuantity(), trade.getProfit(),
                    trade.getProfitRate(), trade.getHoldDays());
        }
    }

    public List<PaperSession> list() {
        List<PaperSession> sessions = jdbc.query("SELECT * FROM paper_job ORDER BY started_at DESC, updated_at DESC",
                sessionMapper());
        for (PaperSession session : sessions) {
            session.setStrategyName(strategyName(session.getStrategyId(), session.getStrategy()));
        }
        return sessions;
    }

    public PaperSession load(String id) {
        List<PaperSession> sessions = jdbc.query("SELECT * FROM paper_job WHERE id = ?", sessionMapper(), id);
        if (sessions.isEmpty()) {
            return null;
        }
        PaperSession session = sessions.get(0);
        session.setStrategyName(strategyName(session.getStrategyId(), session.getStrategy()));
        session.setOrders(jdbc.query("SELECT * FROM paper_order WHERE job_id = ? ORDER BY timestamp, order_id",
                new RowMapper<PaperOrder>() {
                    @Override
                    public PaperOrder mapRow(ResultSet rs, int rowNum) throws SQLException {
                        PaperOrder row = new PaperOrder();
                        row.setOrderId(rs.getLong("order_id"));
                        row.setT(rs.getLong("timestamp"));
                        row.setSide(rs.getString("side"));
                        row.setPrice(getDecimal(rs, "price"));
                        row.setQuantity(getDecimal(rs, "quantity"));
                        return row;
                    }
                }, id));
        session.setTrades(jdbc.query(
                "SELECT buy_time, sell_time, buy_date, sell_date, buy_price, sell_price, quantity, profit, profit_rate, "
                        + "hold_days FROM paper_trade WHERE job_id = ? ORDER BY trade_id",
                new RowMapper<ReportTrade>() {
                    @Override
                    public ReportTrade mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportTrade row = new ReportTrade();
                        row.setBuyTime(rs.getLong("buy_time"));
                        row.setSellTime(rs.getLong("sell_time"));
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
                }, id));
        session.setPositions(openPositions(session.getOrders()));
        return session;
    }

    public void markStopped() {
        long now = System.currentTimeMillis();
        jdbc.update("UPDATE paper_job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE status = ?",
                "STOPPED", now, now, "RUNNING");
    }

    public void markStopped(String id) {
        long now = System.currentTimeMillis();
        jdbc.update("UPDATE paper_job SET status = ?, updated_at = ?, ended_at = COALESCE(ended_at, ?) WHERE id = ?",
                "STOPPED", now, now, id);
    }

    public void delete(String id) {
        jdbc.update("DELETE FROM paper_trade WHERE job_id = ?", id);
        jdbc.update("DELETE FROM paper_order WHERE job_id = ?", id);
        jdbc.update("DELETE FROM paper_job WHERE id = ?", id);
    }

    static List<PaperPosition> openPositions(List<PaperOrder> orders) {
        List<PaperPosition> lots = new ArrayList<PaperPosition>();
        if (orders == null) {
            return lots;
        }
        for (PaperOrder order : orders) {
            if (order.getSide() == null) {
                continue;
            }
            if ("BUY".equals(order.getSide())) {
                PaperPosition lot = new PaperPosition();
                lot.setOrderId(order.getOrderId());
                lot.setPrice(order.getPrice());
                lot.setQuantity(order.getQuantity());
                lot.setBuyFee(DecimalUtils.ZERO);
                lot.setT(order.getT());
                lots.add(lot);
                continue;
            }
            if (!"SELL".equals(order.getSide())) {
                continue;
            }
            BigDecimal left = DecimalUtils.nz(order.getQuantity());
            while (DecimalUtils.isPositive(left) && !lots.isEmpty()) {
                PaperPosition lot = lots.get(0);
                if (DecimalUtils.le(lot.getQuantity(), left)) {
                    left = DecimalUtils.subtract(left, lot.getQuantity());
                    lots.remove(0);
                } else {
                    lot.setQuantity(DecimalUtils.subtract(lot.getQuantity(), left));
                    left = DecimalUtils.ZERO;
                }
            }
        }
        return lots;
    }

    private static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    private RowMapper<PaperSession> sessionMapper() {
        return new RowMapper<PaperSession>() {
            @Override
            public PaperSession mapRow(ResultSet rs, int rowNum) throws SQLException {
                PaperSession row = new PaperSession();
                row.setId(rs.getString("id"));
                row.setStatus(rs.getString("status"));
                row.setSymbol(rs.getString("symbol"));
                row.setStrategy(rs.getString("strategy"));
                row.setStrategyId(rs.getString("strategy_id"));
                String period = rs.getString("period");
                row.setPeriod(period == null || period.trim().isEmpty() ? "1d" : period);
                row.setPollSeconds(rs.getLong("poll_seconds"));
                row.setBalance(getDecimal(rs, "balance"));
                row.setQuantity(getDecimal(rs, "quantity"));
                row.setLastPrice(getDecimal(rs, "last_price"));
                row.setLastTimestamp(rs.getLong("last_timestamp"));
                row.setStartedAt(rs.getLong("started_at"));
                row.setUpdatedAt(rs.getLong("updated_at"));
                long endedAt = rs.getLong("ended_at");
                row.setEndedAt(rs.wasNull() ? null : Long.valueOf(endedAt));
                BigDecimal initialBalance = getDecimal(rs, "initial_balance");
                row.setInitialBalance(initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)
                        ? FeeTemplateService.DEFAULT_INITIAL_BALANCE : initialBalance);
                row.setFees(getDecimal(rs, "fees"));
                row.setReturnPct(getDecimal(rs, "return_pct"));
                row.setTradeCount(getInt(rs, "trade_count"));
                row.setOrderCount(getInt(rs, "order_count"));
                row.setFeeTemplateId(rs.getString("fee_template_id"));
                row.setFeeTemplateName(rs.getString("fee_template_name"));
                row.setFeeMode(rs.getString("fee_mode"));
                BigDecimal feeValue = getDecimal(rs, "fee_value");
                row.setFeeValue(feeValue == null ? DecimalUtils.of("0.001") : feeValue);
                row.setBuyPct(getDecimal(rs, "buy_pct"));
                BigDecimal addPct = getDecimal(rs, "add_pct");
                if (addPct != null) {
                    row.setAddPct(addPct);
                }
                row.setSellPct(getDecimal(rs, "sell_pct"));
                row.setMaxPositionPct(getDecimal(rs, "max_position_pct"));
                row.setStopLossPct(getDecimal(rs, "stop_loss_pct"));
                row.setTakeProfitPct(getDecimal(rs, "take_profit_pct"));
                row.setTrailStopPct(getDecimal(rs, "trail_stop_pct"));
                row.setSpecJson(rs.getString("spec_json"));
                return row;
            }
        };
    }

    private String strategyName(String strategyId, String stored) {
        if (stored != null && !stored.trim().isEmpty()) {
            return stored;
        }
        if (strategyId == null || strategyId.trim().isEmpty()) {
            return null;
        }
        List<String> names = jdbc.query("SELECT name FROM strategy WHERE id = ?",
                new RowMapper<String>() {
                    @Override
                    public String mapRow(ResultSet rs, int rowNum) throws SQLException {
                        return rs.getString("name");
                    }
                }, strategyId.trim());
        return names.isEmpty() ? null : names.get(0);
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
