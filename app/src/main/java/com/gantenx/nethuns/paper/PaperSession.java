package com.gantenx.nethuns.paper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.engine.model.ReportTrade;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaperSession {

    private String id;
    private String status;
    private String symbol;
    private String strategy;
    private String strategyId;
    private String strategyName;
    private String period;
    private Long pollSeconds;
    private BigDecimal balance;
    private BigDecimal quantity;
    private BigDecimal lastPrice;
    private Long lastTimestamp;
    private Long startedAt;
    private Long updatedAt;
    private Long endedAt;
    private BigDecimal initialBalance;
    private BigDecimal equity;
    private BigDecimal returnPct;
    private BigDecimal fees;
    private Integer tradeCount;
    private Integer orderCount;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private BigDecimal feeValue;
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal trailStopPct;
    private List<PaperOrder> orders = new ArrayList<PaperOrder>();
    private List<ReportTrade> trades = new ArrayList<ReportTrade>();
    private List<PaperPosition> positions = new ArrayList<PaperPosition>();

    public void setOrders(List<PaperOrder> orders) {
        this.orders = orders == null ? new ArrayList<PaperOrder>() : orders;
    }

    public void setTrades(List<ReportTrade> trades) {
        this.trades = trades == null ? new ArrayList<ReportTrade>() : trades;
    }

    public void setPositions(List<PaperPosition> positions) {
        this.positions = positions == null ? new ArrayList<PaperPosition>() : positions;
    }
}
