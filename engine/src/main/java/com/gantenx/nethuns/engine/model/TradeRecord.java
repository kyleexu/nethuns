package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import java.util.List;

import lombok.Data;

@Data
public class TradeRecord {
    private BigDecimal balance;
    private BigDecimal cash;
    private BigDecimal initialBalance;
    private BigDecimal feeCount;
    private BigDecimal stopPrice;
    private BigDecimal quantity;
    private BigDecimal positionValue;
    private BigDecimal estimatedCloseFee;
    private BigDecimal paperClosePnl;
    private List<Order> orders;
    private List<Trade> records;

    public TradeRecord() {}

}
