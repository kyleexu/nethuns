package com.gantenx.nethuns.backtest;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;

public class CompiledStrategy {

    private final String name;
    private final RuleBasedTradingStrategy strategy;
    private final Map<String, Map<Long, Double>> chartIndicators;
    private final ReportParams params;
    private final Runnable refresh;

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, Double>> chartIndicators, ReportParams params) {
        this(name, strategy, chartIndicators, params, null);
    }

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, Double>> chartIndicators, ReportParams params, Runnable refresh) {
        this.name = name;
        this.strategy = strategy;
        this.chartIndicators = chartIndicators == null ? new LinkedHashMap<String, Map<Long, Double>>()
                : chartIndicators;
        this.params = params == null ? new ReportParams() : params;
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

    public ReportParams getParams() {
        return params;
    }

    public void refresh() {
        refresh.run();
    }
}
