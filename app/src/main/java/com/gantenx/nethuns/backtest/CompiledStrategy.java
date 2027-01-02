package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;

import java.util.LinkedHashMap;
import java.util.Map;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;

import lombok.Getter;

public class CompiledStrategy {

    @Getter
    private final String name;
    @Getter
    private final RuleBasedTradingStrategy strategy;
    @Getter
    private final Map<String, Map<Long, BigDecimal>> chartIndicators;
    @Getter
    private final ReportParams params;
    private final Runnable refresh;

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, BigDecimal>> chartIndicators, ReportParams params) {
        this(name, strategy, chartIndicators, params, null);
    }

    public CompiledStrategy(String name, RuleBasedTradingStrategy strategy,
            Map<String, Map<Long, BigDecimal>> chartIndicators, ReportParams params, Runnable refresh) {
        this.name = name;
        this.strategy = strategy;
        this.chartIndicators = chartIndicators == null ? new LinkedHashMap<String, Map<Long, BigDecimal>>()
                : chartIndicators;
        this.params = params == null ? new ReportParams() : params;
        this.refresh = refresh == null ? new Runnable() {
            @Override
            public void run() {}
        } : refresh;
    }

    public void refresh() {
        refresh.run();
    }
}
