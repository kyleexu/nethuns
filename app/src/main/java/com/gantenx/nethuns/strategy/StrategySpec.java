package com.gantenx.nethuns.strategy;

import java.util.List;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;

import lombok.Data;

@Data
public class StrategySpec {

    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;

}
