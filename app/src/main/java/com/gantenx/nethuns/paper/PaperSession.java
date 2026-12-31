package com.gantenx.nethuns.paper;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.List;

public class PaperSession {

    private String id;
    private String status;
    private String symbol;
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
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private BigDecimal feeValue;
    private BigDecimal addPct;
    private List<PaperOrder> orders = new ArrayList<PaperOrder>();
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

    public BigDecimal getAddPct() {
        return addPct;
    }

    public void setAddPct(BigDecimal addPct) {
        this.addPct = addPct;
    }

    public List<PaperOrder> getOrders() {
        return orders;
    }

    public void setOrders(List<PaperOrder> orders) {
        this.orders = orders == null ? new ArrayList<PaperOrder>() : orders;
    }

    public List<PaperPosition> getPositions() {
        return positions;
    }

    public void setPositions(List<PaperPosition> positions) {
        this.positions = positions == null ? new ArrayList<PaperPosition>() : positions;
    }
}
