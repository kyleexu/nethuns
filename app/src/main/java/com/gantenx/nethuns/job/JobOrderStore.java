package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;

/**
 * 三种模式共用的订单和成交存储。
 */
@Repository
public class JobOrderStore {

    private final JdbcTemplate jdbc;

    public JobOrderStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void replaceOrders(String jobId, List<JobOrder> orders) {
        jdbc.update("DELETE FROM job_order WHERE job_id = ?", jobId);
        if (orders == null) {
            return;
        }
        for (JobOrder order : orders) {
            jdbc.update(
                    "INSERT INTO job_order (job_id, order_id, timestamp, side, price, quantity, fee, broker, ref_order_id) "
                            + "VALUES (?,?,?,?,?,?,?,?,?)",
                    jobId, order.getOrderId(), order.getTimestamp(), order.getSide(), order.getPrice(),
                    order.getQuantity(), order.getFee(), brokerName(order.getBroker()), emptyToNull(order.getRefOrderId()));
        }
    }

    public void replaceReportOrders(String jobId, List<ReportOrder> orders) {
        List<JobOrder> rows = new ArrayList<JobOrder>();
        if (orders != null) {
            for (int i = 0; i < orders.size(); i++) {
                ReportOrder order = orders.get(i);
                JobOrder row = new JobOrder();
                row.setOrderId(i + 1L);
                row.setTimestamp(order.getT());
                row.setSide(order.getSide());
                row.setPrice(order.getPrice());
                row.setQuantity(order.getQuantity());
                row.setFee(order.getFee());
                row.setBroker(order.getBroker());
                row.setRefOrderId(order.getRefOrderId());
                rows.add(row);
            }
        }
        replaceOrders(jobId, rows);
    }

    public void replaceLedgerOrders(String jobId, List<Order> orders) {
        List<JobOrder> rows = new ArrayList<JobOrder>();
        if (orders != null) {
            for (Order order : orders) {
                JobOrder row = new JobOrder();
                row.setOrderId(order.getOrderId());
                row.setTimestamp(order.getTimestamp());
                row.setSide(order.getType() == null ? null : order.getType().name());
                row.setPrice(order.getPrice());
                row.setQuantity(order.getQuantity());
                row.setFee(order.getFee());
                row.setBroker(order.getBroker());
                row.setRefOrderId(order.getRefOrderId());
                rows.add(row);
            }
        }
        replaceOrders(jobId, rows);
    }

    public void replaceTrades(String jobId, List<ReportTrade> trades) {
        jdbc.update("DELETE FROM job_trade WHERE job_id = ?", jobId);
        if (trades == null) {
            return;
        }
        for (int i = 0; i < trades.size(); i++) {
            ReportTrade trade = trades.get(i);
            jdbc.update(
                    "INSERT INTO job_trade (job_id, trade_id, buy_time, sell_time, buy_date, sell_date, buy_price, "
                            + "sell_price, quantity, profit, profit_rate, hold_days) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                    jobId, i + 1L, trade.getBuyTime(), trade.getSellTime(), trade.getBuyDate(), trade.getSellDate(),
                    trade.getBuyPrice(), trade.getSellPrice(), trade.getQuantity(), trade.getProfit(),
                    trade.getProfitRate(), trade.getHoldDays());
        }
    }

    public List<JobOrder> loadOrders(String jobId) {
        return jdbc.query("SELECT * FROM job_order WHERE job_id = ? ORDER BY timestamp, order_id", orderMapper(), jobId);
    }

    public List<ReportOrder> loadReportOrders(String jobId) {
        List<ReportOrder> rows = new ArrayList<ReportOrder>();
        for (JobOrder order : loadOrders(jobId)) {
            ReportOrder row = new ReportOrder();
            row.setT(order.getTimestamp());
            row.setDate(DateUtils.getDate(order.getTimestamp()));
            row.setSide(order.getSide());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            row.setBroker(order.getBroker());
            row.setRefOrderId(order.getRefOrderId());
            rows.add(row);
        }
        return rows;
    }

    public List<ReportTrade> loadTrades(String jobId, boolean includeTimes) {
        return jdbc.query(
                "SELECT buy_time, sell_time, buy_date, sell_date, buy_price, sell_price, quantity, profit, profit_rate, "
                        + "hold_days FROM job_trade WHERE job_id = ? ORDER BY trade_id",
                new RowMapper<ReportTrade>() {
                    @Override
                    public ReportTrade mapRow(ResultSet rs, int rowNum) throws SQLException {
                        ReportTrade row = new ReportTrade();
                        if (includeTimes) {
                            row.setBuyTime(rs.getLong("buy_time"));
                            row.setSellTime(rs.getLong("sell_time"));
                        }
                        row.setBuyDate(rs.getString("buy_date"));
                        row.setSellDate(rs.getString("sell_date"));
                        row.setBuyPrice(decimal(rs, "buy_price"));
                        row.setSellPrice(decimal(rs, "sell_price"));
                        row.setQuantity(decimal(rs, "quantity"));
                        row.setProfit(decimal(rs, "profit"));
                        row.setProfitRate(decimal(rs, "profit_rate"));
                        row.setHoldDays(rs.getLong("hold_days"));
                        return row;
                    }
                }, jobId);
    }

    public void delete(String jobId) {
        jdbc.update("DELETE FROM job_trade WHERE job_id = ?", jobId);
        jdbc.update("DELETE FROM job_order WHERE job_id = ?", jobId);
    }

    private static RowMapper<JobOrder> orderMapper() {
        return new RowMapper<JobOrder>() {
            @Override
            public JobOrder mapRow(ResultSet rs, int rowNum) throws SQLException {
                JobOrder row = new JobOrder();
                row.setJobId(rs.getString("job_id"));
                row.setOrderId(rs.getLong("order_id"));
                row.setTimestamp(rs.getLong("timestamp"));
                row.setSide(rs.getString("side"));
                row.setPrice(decimal(rs, "price"));
                row.setQuantity(decimal(rs, "quantity"));
                row.setFee(decimal(rs, "fee"));
                row.setBroker(parseBroker(rs.getString("broker")));
                row.setRefOrderId(rs.getString("ref_order_id"));
                return row;
            }
        };
    }

    private static String brokerName(BrokerKind broker) {
        return broker == null ? null : broker.name();
    }

    private static BrokerKind parseBroker(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : BrokerKind.valueOf(raw);
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }

    private static BigDecimal decimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return rs.wasNull() ? null : value;
    }
}
