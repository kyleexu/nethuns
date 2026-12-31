package com.gantenx.nethuns.paper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gantenx.nethuns.engine.model.ReportTrade;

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
    private String specJson;
    private List<PaperOrder> orders = new ArrayList<PaperOrder>();
    private List<ReportTrade> trades = new ArrayList<ReportTrade>();
    private List<PaperPosition> positions = new ArrayList<PaperPosition>();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getStrategyId() {
        return strategyId;
    }

    public void setStrategyId(String strategyId) {
        this.strategyId = strategyId;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public Long getPollSeconds() {
        return pollSeconds;
    }

    public void setPollSeconds(Long pollSeconds) {
        this.pollSeconds = pollSeconds;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getLastPrice() {
        return lastPrice;
    }

    public void setLastPrice(BigDecimal lastPrice) {
        this.lastPrice = lastPrice;
    }

    public Long getLastTimestamp() {
        return lastTimestamp;
    }

    public void setLastTimestamp(Long lastTimestamp) {
        this.lastTimestamp = lastTimestamp;
    }

    public Long getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Long startedAt) {
        this.startedAt = startedAt;
    }

    public Long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Long endedAt) {
        this.endedAt = endedAt;
    }

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
    }

    public BigDecimal getEquity() {
        return equity;
    }

    public void setEquity(BigDecimal equity) {
        this.equity = equity;
    }

    public BigDecimal getReturnPct() {
        return returnPct;
    }

    public void setReturnPct(BigDecimal returnPct) {
        this.returnPct = returnPct;
    }

    public BigDecimal getFees() {
        return fees;
    }

    public void setFees(BigDecimal fees) {
        this.fees = fees;
    }

    public Integer getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(Integer tradeCount) {
        this.tradeCount = tradeCount;
    }

    public Integer getOrderCount() {
        return orderCount;
    }

    public void setOrderCount(Integer orderCount) {
        this.orderCount = orderCount;
    }

    public String getFeeTemplateId() {
        return feeTemplateId;
    }

    public void setFeeTemplateId(String feeTemplateId) {
        this.feeTemplateId = feeTemplateId;
    }

    public String getFeeTemplateName() {
        return feeTemplateName;
    }

    public void setFeeTemplateName(String feeTemplateName) {
        this.feeTemplateName = feeTemplateName;
    }

    public String getFeeMode() {
        return feeMode;
    }

    public void setFeeMode(String feeMode) {
        this.feeMode = feeMode;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public void setFeeValue(BigDecimal feeValue) {
        this.feeValue = feeValue;
    }

    public BigDecimal getBuyPct() {
        return buyPct;
    }

    public void setBuyPct(BigDecimal buyPct) {
        this.buyPct = buyPct;
    }

    public BigDecimal getAddPct() {
        return addPct;
    }

    public void setAddPct(BigDecimal addPct) {
        this.addPct = addPct;
    }

    public BigDecimal getSellPct() {
        return sellPct;
    }

    public void setSellPct(BigDecimal sellPct) {
        this.sellPct = sellPct;
    }

    public BigDecimal getMaxPositionPct() {
        return maxPositionPct;
    }

    public void setMaxPositionPct(BigDecimal maxPositionPct) {
        this.maxPositionPct = maxPositionPct;
    }

    public BigDecimal getStopLossPct() {
        return stopLossPct;
    }

    public void setStopLossPct(BigDecimal stopLossPct) {
        this.stopLossPct = stopLossPct;
    }

    public BigDecimal getTakeProfitPct() {
        return takeProfitPct;
    }

    public void setTakeProfitPct(BigDecimal takeProfitPct) {
        this.takeProfitPct = takeProfitPct;
    }

    public BigDecimal getTrailStopPct() {
        return trailStopPct;
    }

    public void setTrailStopPct(BigDecimal trailStopPct) {
        this.trailStopPct = trailStopPct;
    }

    @JsonIgnore
    public String getSpecJson() {
        return specJson;
    }

    public void setSpecJson(String specJson) {
        this.specJson = specJson;
    }

    public List<PaperOrder> getOrders() {
        return orders;
    }

    public void setOrders(List<PaperOrder> orders) {
        this.orders = orders == null ? new ArrayList<PaperOrder>() : orders;
    }

    public List<ReportTrade> getTrades() {
        return trades;
    }

    public void setTrades(List<ReportTrade> trades) {
        this.trades = trades == null ? new ArrayList<ReportTrade>() : trades;
    }

    public List<PaperPosition> getPositions() {
        return positions;
    }

    public void setPositions(List<PaperPosition> positions) {
        this.positions = positions == null ? new ArrayList<PaperPosition>() : positions;
    }
}
