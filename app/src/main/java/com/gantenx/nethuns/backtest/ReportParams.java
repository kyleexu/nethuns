package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;

import java.util.List;

public class ReportParams {

    private Integer rsiPeriod;
    private BigDecimal rsiBuy;
    private BigDecimal rsiSell;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal trailStopPct;
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;
    private String strategyId;
    private String strategyName;
    private BigDecimal initialBalance;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private BigDecimal feeValue;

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

    public List<IndicatorSpec> getIndicators() {
        return indicators;
    }

    public void setIndicators(List<IndicatorSpec> indicators) {
        this.indicators = indicators;
    }

    public RuleSpec getEntry() {
        return entry;
    }

    public void setEntry(RuleSpec entry) {
        this.entry = entry;
    }

    public RuleSpec getExit() {
        return exit;
    }

    public void setExit(RuleSpec exit) {
        this.exit = exit;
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

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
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
}
