package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BacktestJob {

    private String id;
    private String status;
    private String symbol;
    private String period;
    private String startDate;
    private String endDate;
    private String strategy;
    private String strategyId;
    private String error;
    private BigDecimal initialBalance;
    private BigDecimal finalBalance;
    private BigDecimal returnPct;
    private BigDecimal buyHoldReturnPct;
    private BigDecimal fees;
    private Integer tradeCount;
    private Integer orderCount;
    private Integer winCount;
    private Integer lossCount;
    private BigDecimal winRate;
    private BigDecimal maxDrawdownPct;
    private String feeTemplateId;
    private long createdAt;
    private long updatedAt;

}
