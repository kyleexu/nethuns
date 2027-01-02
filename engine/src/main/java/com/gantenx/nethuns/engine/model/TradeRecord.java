package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TradeRecord {
    private BigDecimal balance;
    private BigDecimal initialBalance;
    private BigDecimal feeCount;
    private List<Order> orders;
    private List<Trade> records;

    public TradeRecord() {}

}
