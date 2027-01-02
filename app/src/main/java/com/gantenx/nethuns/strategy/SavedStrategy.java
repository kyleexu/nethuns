package com.gantenx.nethuns.strategy;

import java.math.BigDecimal;

import java.util.List;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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

    public StrategySpec toSpec() {
        StrategySpec spec = new StrategySpec();
        spec.setIndicators(indicators);
        spec.setEntry(entry);
        spec.setExit(exit);
        return spec;
    }
}
