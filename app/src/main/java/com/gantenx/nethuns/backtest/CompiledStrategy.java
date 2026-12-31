package com.gantenx.nethuns.backtest;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;

public class CompiledStrategy {

    private final String name;
    private final RuleBasedTradingStrategy strategy;
    private final Map<String, Map<Long, Double>> chartIndicators;
    private final Map<String, Object> params;
    private final Runnable refresh;

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, Double>> chartIndicators, Map<String, Object> params) {
        this(name, strategy, chartIndicators, params, null);
    }

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, Double>> chartIndicators, Map<String, Object> params, Runnable refresh) {
        this.name = name;
        this.strategy = strategy;
        this.chartIndicators = chartIndicators == null ? new LinkedHashMap<String, Map<Long, Double>>()
                : chartIndicators;
        this.params = params == null ? new LinkedHashMap<String, Object>() : params;
        this.refresh = refresh == null ? new Runnable() {
            @Override
            public void run() {}
        } : refresh;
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

    public void refresh() {
        refresh.run();
    }
}
