package com.gantenx.nethuns.model.job;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.commons.enums.BrokerKind;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import lombok.Data;

/**
 * 回测、仿真、实盘共用的任务。
 */
@Data
@JsonIgnoreProperties({"strategyRun", "trading", "brokerKind"})
public class Job {

    private String id;
    private TradeMode type;
    private JobStatus status;
    private String symbol;
    private String period;
    private String strategy;
    private String strategyId;
    private String error;
    private BigDecimal initialBalance;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private BigDecimal feeValue;
    private String startDate;
    private String endDate;
    private Long pollSeconds;
    private BigDecimal balance;
    private BigDecimal quantity;
    private BigDecimal lastPrice;
    private Long lastTimestamp;
    private BigDecimal equity;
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
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal trailStopPct;
    private long createdAt;
    private long updatedAt;
    private Long endedAt;
    private List<JobOrder> orders = new ArrayList<JobOrder>();
    private List<ReportTrade> trades = new ArrayList<ReportTrade>();
    private List<JobPosition> positions = new ArrayList<JobPosition>();
    private StrategyRun strategyRun;
    private TradingConfig trading;
    private BrokerKind brokerKind;

    public String getStrategyName() {
        return strategy;
    }

    public void setStrategyName(String strategyName) {
        this.strategy = strategyName;
    }

    public Long getStartedAt() {
        return createdAt == 0L ? null : Long.valueOf(createdAt);
    }

    public void setStartedAt(Long startedAt) {
        if (startedAt != null) {
            this.createdAt = startedAt.longValue();
        }
    }

    public void setOrders(List<JobOrder> orders) {
        this.orders = orders == null ? new ArrayList<JobOrder>() : orders;
    }

    public void setTrades(List<ReportTrade> trades) {
        this.trades = trades == null ? new ArrayList<ReportTrade>() : trades;
    }

    public void setPositions(List<JobPosition> positions) {
        this.positions = positions == null ? new ArrayList<JobPosition>() : positions;
    }
}
