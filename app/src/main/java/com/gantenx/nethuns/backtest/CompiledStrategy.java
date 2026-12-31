package com.gantenx.nethuns.backtest;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;

public class CompiledStrategy {

    private final String name;
    private final RuleBasedTradingStrategy strategy;
    private final Map<String, Map<Long, Double>> chartIndicators;
    private final Map<String, Object> params;

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, Double>> chartIndicators, Map<String, Object> params) {
        this.name = name;
        this.strategy = strategy;
        this.chartIndicators = chartIndicators == null ? new LinkedHashMap<String, Map<Long, Double>>()
                : chartIndicators;
        this.params = params == null ? new LinkedHashMap<String, Object>() : params;
    }

    public String getName() {
        return name;
    }

    public RuleBasedTradingStrategy getStrategy() {
        return strategy;
    }

    public Map<String, Map<Long, Double>> getChartIndicators() {
        return chartIndicators;
    }

    public Map<String, Object> getParams() {
        return params;
    }
}
