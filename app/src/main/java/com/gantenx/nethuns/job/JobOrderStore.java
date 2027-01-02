package com.gantenx.nethuns.job;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.persistence.JobOrderRow;
import com.gantenx.nethuns.persistence.JobTradeRow;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.model.JobOrder;

/**
 * 三种模式共用的订单和成交存储。
 */
@Repository
public class JobOrderStore {

    private final com.gantenx.nethuns.persistence.JobOrderRepository orderTable;
    private final com.gantenx.nethuns.persistence.JobTradeRepository tradeTable;

    public JobOrderStore(JdbcTemplate jdbc) {
        this.orderTable = new com.gantenx.nethuns.persistence.JobOrderRepository(jdbc);
        this.tradeTable = new com.gantenx.nethuns.persistence.JobTradeRepository(jdbc);
    }

    public void replaceOrders(String jobId, List<JobOrder> orders) {
        List<JobOrderRow> rows = new ArrayList<JobOrderRow>();
        if (orders != null) {
            for (JobOrder order : orders) {
                JobOrderRow row = new JobOrderRow();
                row.setJobId(jobId);
                row.setOrderId(order.getOrderId());
                row.setTimestamp(Long.valueOf(order.getTimestamp()));
                row.setSide(order.getSide());
                row.setPrice(order.getPrice());
                row.setQuantity(order.getQuantity());
                row.setFee(order.getFee());
                row.setBroker(brokerName(order.getBroker()));
                row.setRefOrderId(order.getRefOrderId());
                rows.add(row);
            }
        }
        orderTable.replace(jobId, rows);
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
        List<JobTradeRow> rows = new ArrayList<JobTradeRow>();
        if (trades != null) {
            for (int i = 0; i < trades.size(); i++) {
                ReportTrade trade = trades.get(i);
                JobTradeRow row = new JobTradeRow();
                row.setJobId(jobId);
                row.setTradeId(i + 1L);
                row.setBuyTime(trade.getBuyTime());
                row.setSellTime(trade.getSellTime());
                row.setBuyDate(trade.getBuyDate());
                row.setSellDate(trade.getSellDate());
                row.setBuyPrice(trade.getBuyPrice());
                row.setSellPrice(trade.getSellPrice());
                row.setQuantity(trade.getQuantity());
                row.setProfit(trade.getProfit());
                row.setProfitRate(trade.getProfitRate());
                row.setHoldDays(trade.getHoldDays());
                rows.add(row);
            }
        }
        tradeTable.replace(jobId, rows);
    }

    public List<JobOrder> loadOrders(String jobId) {
        List<JobOrder> orders = new ArrayList<JobOrder>();
        for (JobOrderRow row : orderTable.list(jobId)) {
            JobOrder order = new JobOrder();
            order.setJobId(row.getJobId());
            order.setOrderId(row.getOrderId());
            order.setTimestamp(row.getTimestamp() == null ? 0L : row.getTimestamp().longValue());
            order.setSide(row.getSide());
            order.setPrice(row.getPrice());
            order.setQuantity(row.getQuantity());
            order.setFee(row.getFee());
            order.setBroker(parseBroker(row.getBroker()));
            order.setRefOrderId(row.getRefOrderId());
            orders.add(order);
        }
        return orders;
    }

    public List<ReportOrder> loadReportOrders(String jobId) {
        List<ReportOrder> orders = new ArrayList<ReportOrder>();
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
            orders.add(row);
        }
        return orders;
    }

    public List<ReportTrade> loadTrades(String jobId, boolean includeTimes) {
        List<ReportTrade> trades = new ArrayList<ReportTrade>();
        for (JobTradeRow row : tradeTable.list(jobId)) {
            ReportTrade trade = new ReportTrade();
            if (includeTimes) {
                trade.setBuyTime(row.getBuyTime() == null ? 0L : row.getBuyTime().longValue());
                trade.setSellTime(row.getSellTime() == null ? 0L : row.getSellTime().longValue());
            }
            trade.setBuyDate(row.getBuyDate());
            trade.setSellDate(row.getSellDate());
            trade.setBuyPrice(row.getBuyPrice());
            trade.setSellPrice(row.getSellPrice());
            trade.setQuantity(row.getQuantity());
            trade.setProfit(row.getProfit());
            trade.setProfitRate(row.getProfitRate());
            trade.setHoldDays(row.getHoldDays() == null ? 0L : row.getHoldDays().longValue());
            trades.add(trade);
        }
        return trades;
    }

    public void delete(String jobId) {
        tradeTable.delete(jobId);
        orderTable.delete(jobId);
    }

    private static String brokerName(BrokerKind broker) {
        return broker == null ? null : broker.name();
    }

    private static BrokerKind parseBroker(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : BrokerKind.valueOf(raw);
    }
}
