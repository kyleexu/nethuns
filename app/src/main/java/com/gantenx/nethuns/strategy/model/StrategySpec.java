package com.gantenx.nethuns.strategy.model;

import java.util.List;

import lombok.Data;

@Data
public class StrategySpec {

    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;

}
