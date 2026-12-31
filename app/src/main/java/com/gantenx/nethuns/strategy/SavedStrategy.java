package com.gantenx.nethuns.strategy;

import java.util.List;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;

public class SavedStrategy {

    private String id;
    private String name;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;
    private Double stopLossPct;
    private Double takeProfitPct;
    private Double buyPct;
    private Double addPct;
    private Double sellPct;
    private Double maxPositionPct;
    private Double trailStopPct;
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
