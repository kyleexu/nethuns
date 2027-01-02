package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.commons.enums.BrokerKind;
import com.gantenx.nethuns.model.job.JobOrder;
import com.gantenx.nethuns.persistence.JobOrderRow;
import java.util.ArrayList;
import java.util.List;

public class JobOrderConverter {

    public static List<JobOrderRow> toRows(String jobId, List<JobOrder> orders) {
        List<JobOrderRow> rows = new ArrayList<JobOrderRow>();
        if (orders == null) {
            return rows;
        }
        for (JobOrder order : orders) {
            rows.add(toRow(jobId, order));
        }
        return rows;
    }

    public static JobOrderRow toRow(String jobId, JobOrder order) {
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
        return row;
    }

    public static List<JobOrder> toOrders(List<JobOrderRow> rows) {
        List<JobOrder> orders = new ArrayList<JobOrder>();
        for (JobOrderRow row : rows) {
            orders.add(toOrder(row));
        }
        return orders;
    }

    public static JobOrder toOrder(JobOrderRow row) {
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
        return order;
    }

    private static String brokerName(BrokerKind broker) {
        return broker == null ? null : broker.name();
    }

    private static BrokerKind parseBroker(String raw) {
        return raw == null || raw.trim().isEmpty() ? null : BrokerKind.valueOf(raw);
    }
}
