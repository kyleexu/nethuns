package com.gantenx.nethuns.backtest;

import java.util.List;

public class ReportParams {

    private Integer rsiPeriod;
    private Double rsiBuy;
    private Double rsiSell;
    private Double stopLossPct;
    private Double takeProfitPct;
    private Double trailStopPct;
    private Double buyPct;
    private Double addPct;
    private Double sellPct;
    private Double maxPositionPct;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;
    private String strategyId;
    private String strategyName;
    private Double initialBalance;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private Double feeValue;

    public Integer getRsiPeriod() {
        return rsiPeriod;
    }

    public void setRsiPeriod(Integer rsiPeriod) {
        this.rsiPeriod = rsiPeriod;
    }

    public Double getRsiBuy() {
        return rsiBuy;
    }

    public void setRsiBuy(Double rsiBuy) {
        this.rsiBuy = rsiBuy;
    }

    public Double getRsiSell() {
        return rsiSell;
    }

    public void setRsiSell(Double rsiSell) {
        this.rsiSell = rsiSell;
    }

    public Double getStopLossPct() {
        return stopLossPct;
    }

    public void setStopLossPct(Double stopLossPct) {
        this.stopLossPct = stopLossPct;
    }

    public Double getTakeProfitPct() {
        return takeProfitPct;
    }

    public void setTakeProfitPct(Double takeProfitPct) {
        this.takeProfitPct = takeProfitPct;
    }

    public Double getTrailStopPct() {
        return trailStopPct;
    }

    public void setTrailStopPct(Double trailStopPct) {
        this.trailStopPct = trailStopPct;
    }

    public Double getBuyPct() {
        return buyPct;
    }

    public void setBuyPct(Double buyPct) {
        this.buyPct = buyPct;
    }

    public Double getAddPct() {
        return addPct;
    }

    public void setAddPct(Double addPct) {
        this.addPct = addPct;
    }

    public Double getSellPct() {
        return sellPct;
    }

    public void setSellPct(Double sellPct) {
        this.sellPct = sellPct;
    }

    public Double getMaxPositionPct() {
        return maxPositionPct;
    }

    public void setMaxPositionPct(Double maxPositionPct) {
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

    public Double getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(Double initialBalance) {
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

    public Double getFeeValue() {
        return feeValue;
    }

    public void setFeeValue(Double feeValue) {
        this.feeValue = feeValue;
    }
}
