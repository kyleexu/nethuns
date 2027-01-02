package com.gantenx.nethuns.model.report;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class ReportSummary {
    private String id;
    private String strategy;
    private String strategyId;
    private String period;
    private String symbol;
    private String startDate;
    private String endDate;
    private BigDecimal initialBalance;
    private BigDecimal finalBalance;
    private BigDecimal returnPct;
    private BigDecimal buyHoldReturnPct;
    private Integer tradeCount;
    private Integer orderCount;
    private String exportedAt;
    private long modifiedAt;
    private BigDecimal fees;
    private Integer winCount;
    private Integer lossCount;
    private BigDecimal winRate;
    private BigDecimal maxDrawdownPct;

}
