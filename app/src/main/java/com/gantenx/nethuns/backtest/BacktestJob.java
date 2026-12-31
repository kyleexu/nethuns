package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;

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
    private Integer rsiPeriod;
    private BigDecimal rsiBuy;
    private BigDecimal rsiSell;
    private String specJson;
    private long createdAt;
    private long updatedAt;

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

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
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

    /** Report and job share one id after they were merged. */
    public String getReportId() {
        return "SUCCEEDED".equals(status) ? id : null;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
    }

    public BigDecimal getFinalBalance() {
        return finalBalance;
    }

    public void setFinalBalance(BigDecimal finalBalance) {
        this.finalBalance = finalBalance;
    }

    public BigDecimal getReturnPct() {
        return returnPct;
    }

    public void setReturnPct(BigDecimal returnPct) {
        this.returnPct = returnPct;
    }

    public BigDecimal getBuyHoldReturnPct() {
        return buyHoldReturnPct;
    }

    public void setBuyHoldReturnPct(BigDecimal buyHoldReturnPct) {
        this.buyHoldReturnPct = buyHoldReturnPct;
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

    public Integer getWinCount() {
        return winCount;
    }

    public void setWinCount(Integer winCount) {
        this.winCount = winCount;
    }

    public Integer getLossCount() {
        return lossCount;
    }

    public void setLossCount(Integer lossCount) {
        this.lossCount = lossCount;
    }

    public BigDecimal getWinRate() {
        return winRate;
    }

    public void setWinRate(BigDecimal winRate) {
        this.winRate = winRate;
    }

    public BigDecimal getMaxDrawdownPct() {
        return maxDrawdownPct;
    }

    public void setMaxDrawdownPct(BigDecimal maxDrawdownPct) {
        this.maxDrawdownPct = maxDrawdownPct;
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

    public Integer getRsiPeriod() {
        return rsiPeriod;
    }

    public void setRsiPeriod(Integer rsiPeriod) {
        this.rsiPeriod = rsiPeriod;
    }

    public BigDecimal getRsiBuy() {
        return rsiBuy;
    }

    public void setRsiBuy(BigDecimal rsiBuy) {
        this.rsiBuy = rsiBuy;
    }

    public BigDecimal getRsiSell() {
        return rsiSell;
    }

    public void setRsiSell(BigDecimal rsiSell) {
        this.rsiSell = rsiSell;
    }

    @JsonIgnore
    public String getSpecJson() {
        return specJson;
    }

    public void setSpecJson(String specJson) {
        this.specJson = specJson;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
