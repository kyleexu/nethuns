package com.gantenx.nethuns.paper;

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
    private Double balance;
    private Double quantity;
    private Double lastPrice;
    private Long lastTimestamp;
    private Long startedAt;
    private Long updatedAt;
    private Double initialBalance;
    private Double equity;
    private Double returnPct;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private Double feeValue;
    private Double addPct;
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

    public Double getBalance() {
        return balance;
    }

    public void setBalance(Double balance) {
        this.balance = balance;
    }

    public Double getQuantity() {
        return quantity;
    }

    public void setQuantity(Double quantity) {
        this.quantity = quantity;
    }

    public Double getLastPrice() {
        return lastPrice;
    }

    public void setLastPrice(Double lastPrice) {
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

    public Double getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(Double initialBalance) {
        this.initialBalance = initialBalance;
    }

    public Double getEquity() {
        return equity;
    }

    public void setEquity(Double equity) {
        this.equity = equity;
    }

    public Double getReturnPct() {
        return returnPct;
    }

    public void setReturnPct(Double returnPct) {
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

    public Double getFeeValue() {
        return feeValue;
    }

    public void setFeeValue(Double feeValue) {
        this.feeValue = feeValue;
    }

    public Double getAddPct() {
        return addPct;
    }

    public void setAddPct(Double addPct) {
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
