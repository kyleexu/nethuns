package com.gantenx.nethuns.strategy;

import java.math.BigDecimal;

import java.util.List;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;

public class SavedStrategy {

    private String id;
    private String name;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private BigDecimal trailStopPct;
    private long createdAt;
    private long updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public BigDecimal getTrailStopPct() {
        return trailStopPct;
    }

    public void setTrailStopPct(BigDecimal trailStopPct) {
        this.trailStopPct = trailStopPct;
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

    public StrategySpec toSpec() {
        StrategySpec spec = new StrategySpec();
        spec.setIndicators(indicators);
        spec.setEntry(entry);
        spec.setExit(exit);
        spec.setStopLossPct(stopLossPct);
        spec.setTakeProfitPct(takeProfitPct);
        spec.setBuyPct(buyPct);
        spec.setAddPct(addPct);
        spec.setSellPct(sellPct);
        spec.setMaxPositionPct(maxPositionPct);
        spec.setTrailStopPct(trailStopPct);
        return spec;
    }
}
