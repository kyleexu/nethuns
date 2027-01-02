package com.gantenx.nethuns.persistence;

import java.math.BigDecimal;
import lombok.Data;

/** `job` 表的一行。`strategyName` 只在联表查询时填入。 */
@Data
public class JobRow {

    private String id;
    private String type;
    private String status;
    private String error;
    private String symbol;
    private String strategyId;
    private String strategyName;
    private String period;
    private String startDate;
    private String endDate;
    private Long pollSeconds;
    private BigDecimal initialBalance;
    private BigDecimal balance;
    private BigDecimal quantity;
    private BigDecimal lastPrice;
    private Long lastTimestamp;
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
    private Long endedAt;
}
