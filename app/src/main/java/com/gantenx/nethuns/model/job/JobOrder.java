package com.gantenx.nethuns.model.job;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.BrokerKind;
import lombok.Data;

/**
 * 回测、仿真、实盘共用的订单。模拟成交没有 broker 和外部订单号。
 */
@Data
public class JobOrder {

    private String jobId;
    private long orderId;
    private long timestamp;
    private String side;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal fee;
    private BrokerKind broker;
    private String refOrderId;

    public long getT() {
        return timestamp;
    }

    public void setT(long t) {
        this.timestamp = t;
    }
}
