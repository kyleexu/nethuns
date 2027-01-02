package com.gantenx.nethuns.persistence;

import java.math.BigDecimal;
import lombok.Data;

/** `job_trade` 表的一行。 */
@Data
public class JobTradeRow {

    private String jobId;
    private long tradeId;
    private Long buyTime;
    private Long sellTime;
    private String buyDate;
    private String sellDate;
    private BigDecimal buyPrice;
    private BigDecimal sellPrice;
    private BigDecimal quantity;
    private BigDecimal profit;
    private BigDecimal profitRate;
    private Long holdDays;
}
