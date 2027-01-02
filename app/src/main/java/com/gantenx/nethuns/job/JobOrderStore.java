package com.gantenx.nethuns.job;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.model.job.JobOrder;
import com.gantenx.nethuns.model.converter.JobOrderConverter;
import com.gantenx.nethuns.model.converter.JobTradeConverter;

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
        orderTable.replace(jobId, JobOrderConverter.toRows(jobId, orders));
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
        tradeTable.replace(jobId, JobTradeConverter.toRows(jobId, trades));
    }

    public List<JobOrder> loadOrders(String jobId) {
        return JobOrderConverter.toOrders(orderTable.list(jobId));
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
        return JobTradeConverter.toTrades(tradeTable.list(jobId), includeTimes);
    }

    public void delete(String jobId) {
        tradeTable.delete(jobId);
        orderTable.delete(jobId);
    }
}
