package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import java.util.List;

public class TradeRecord {
    private BigDecimal balance;
    private BigDecimal initialBalance;
    private BigDecimal feeCount;
    private List<Order> orders;
    private List<Trade> records;

    public List<Trade> getRecords() {
        return records;
    }

    public void setRecords(List<Trade> records) {
        this.records = records;
    }

    public TradeRecord() {}

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
    }

    public BigDecimal getFeeCount() {
        return feeCount;
    }

    public void setFeeCount(BigDecimal feeCount) {
        this.feeCount = feeCount;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public void setOrders(List<Order> orders) {
        this.orders = orders;
    }
}
