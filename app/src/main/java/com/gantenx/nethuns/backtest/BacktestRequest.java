package com.gantenx.nethuns.backtest;

import java.util.List;

public class BacktestRequest {

    private String symbol = "QQQUSD";
    private String startDate = "20240101";
    private String endDate = "20241001";
    private String period = "1d";
    private String strategy = "RSI";
    private String strategyId;
    private String strategyName;
    private Double rsiBuy = 30.0;
    private Double rsiSell = 70.0;
    private Integer rsiPeriod;
    private Double initialBalance;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private Double feeValue;
    private Double stopLossPct;
    private Double takeProfitPct;
    private Double buyPct;
    private Double addPct;
    private Double sellPct;
    private Double maxPositionPct;
    private Double trailStopPct;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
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

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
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

    public Integer getRsiPeriod() {
        return rsiPeriod;
    }

    public void setRsiPeriod(Integer rsiPeriod) {
        this.rsiPeriod = rsiPeriod;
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

    public Double getTrailStopPct() {
        return trailStopPct;
    }

    public void setTrailStopPct(Double trailStopPct) {
        this.trailStopPct = trailStopPct;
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

    public boolean hasRuleSpec() {
        return entry != null || exit != null || (indicators != null && !indicators.isEmpty());
    }
}
