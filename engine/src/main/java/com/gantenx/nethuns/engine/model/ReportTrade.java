package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class ReportTrade {

    private Long buyTime;
    private Long sellTime;
    private String buyDate;
    private String sellDate;
    private BigDecimal buyPrice;
    private BigDecimal sellPrice;
    private BigDecimal quantity;
    private BigDecimal profit;
    private BigDecimal profitRate;
    private long holdDays;

}
