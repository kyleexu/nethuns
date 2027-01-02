package com.gantenx.nethuns.strategy.service;

import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.strategy.model.ReportParams;
import com.gantenx.nethuns.strategy.model.RuleSpec;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.engine.rule.RisingEdgeRule;
import com.gantenx.nethuns.engine.rule.Rule;

public final class StrategyCompiler {

    private StrategyCompiler() {}

    public static CompiledStrategy compile(StrategyRun strategy, Map<Long, Candle> klineMap,
            ExecutorConfig config) {
        if (strategy == null || !strategy.hasRuleSpec()) {
            return compileDefaultRsi(strategy, klineMap, config);
        }
        if (strategy.getEntry() == null || strategy.getExit() == null) {
            throw new IllegalArgumentException("entry and exit rules are required");
        }

        IndicatorBook book = new IndicatorBook(klineMap);
        List<IndicatorSpec> specs = strategy.getIndicators() == null ? new ArrayList<IndicatorSpec>()
                : strategy.getIndicators();
        for (IndicatorSpec spec : specs) {
            book.add(spec);
        }

        Rule entry = compileSignal(book, strategy.getEntry(), klineMap);
        Rule exit = compileSignal(book, strategy.getExit(), klineMap);
        String name = strategyName(strategy);
        RuleBasedTradingStrategy tradingStrategy = new RuleBasedTradingStrategy(name, entry, exit, config);

        ReportParams params = sizeParams(strategy, config);
        params.setIndicators(specs);
        params.setEntry(strategy.getEntry());
        params.setExit(strategy.getExit());
        return new CompiledStrategy(name, tradingStrategy, book.chartSeries(), params, refreshRules(book, entry, exit));
    }

    public static void applyRiskAndSize(StrategyRun strategy, ExecutorConfig config) {
        if (strategy == null || config == null) {
            return;
        }
        if (strategy.getStopLossPct() != null && DecimalUtils.gt(strategy.getStopLossPct(), DecimalUtils.ZERO)) {
            config.setStopLossPercentage(strategy.getStopLossPct());
        }
        if (strategy.getTakeProfitPct() != null && DecimalUtils.gt(strategy.getTakeProfitPct(), DecimalUtils.ZERO)) {
            config.setTakeProfitPercentage(strategy.getTakeProfitPct());
        }
        if (strategy.getTrailStopPct() != null && DecimalUtils.gt(strategy.getTrailStopPct(), DecimalUtils.ZERO)) {
            config.setTrailStopPercentage(strategy.getTrailStopPct());
        }
        config.setDefaultBuyProportion(proportionOrDefault(strategy.getBuyPct()));
        BigDecimal addPct = strategy.getAddPct() != null ? strategy.getAddPct() : strategy.getBuyPct();
        config.setDefaultAddProportion(proportionOrDefault(addPct));
        config.setDefaultSellProportion(proportionOrDefault(strategy.getSellPct()));
        config.setMaxPositionPercentage(strategy.getMaxPositionPct() == null ? DecimalUtils.HUNDRED
                : StrategyPercents.sizeOrDefault(strategy.getMaxPositionPct(), "maxPositionPct"));
    }

    private static Proportion proportionOrDefault(BigDecimal pct) {
        if (pct == null) {
            return Proportion.PROPORTION_OF_100;
        }
        return StrategyPercents.proportion(pct);
    }

    private static ReportParams sizeParams(StrategyRun strategy, ExecutorConfig config) {
        ReportParams params = new ReportParams();
        params.setStopLossPct(config.getStopLossPercentage());
        params.setTakeProfitPct(config.getTakeProfitPercentage());
        params.setTrailStopPct(config.getTrailStopPercentage());
        params.setBuyPct(DecimalUtils.of(config.getDefaultBuyProportion().getValue()));
        params.setAddPct(DecimalUtils.of(config.getDefaultAddProportion().getValue()));
        params.setSellPct(DecimalUtils.of(config.getDefaultSellProportion().getValue()));
        params.setMaxPositionPct(config.getMaxPositionPercentage());
        if (strategy != null && strategy.getStrategyId() != null) {
            params.setStrategyId(strategy.getStrategyId());
        }
        return params;
    }

    private static Rule edge(Rule rule, Map<Long, Candle> klineMap) {
        return new RisingEdgeRule(rule, klineMap);
    }

    /**
     * The whole entry or exit expression is edged together.
     * Nested {@code all}/{@code any} groups and legacy single-level rules use the same edge.
     */
    private static Rule compileSignal(IndicatorBook book, RuleSpec spec, Map<Long, Candle> klineMap) {
        return edge(RuleCompiler.compile(book, spec), klineMap);
    }

    private static Runnable refreshRules(final IndicatorBook book, final Rule entry, final Rule exit) {
        return new Runnable() {
            @Override
            public void run() {
                if (book != null) {
                    book.refresh();
                }
                entry.refresh();
                exit.refresh();
            }
        };
    }

    private static String strategyName(StrategyRun strategy) {
        if (strategy.getStrategyName() != null && !strategy.getStrategyName().trim().isEmpty()) {
            return strategy.getStrategyName().trim();
        }
        if (strategy.getStrategy() == null || strategy.getStrategy().trim().isEmpty()
                || "RSI".equalsIgnoreCase(strategy.getStrategy())) {
            return "RULES";
        }
        return strategy.getStrategy().trim();
    }

    private static CompiledStrategy compileDefaultRsi(StrategyRun strategy, Map<Long, Candle> klineMap,
            ExecutorConfig config) {
        int period = strategy != null && strategy.getRsiPeriod() != null ? strategy.getRsiPeriod() : Constants.RSI_PERIOD;
        BigDecimal buy = strategy != null && strategy.getRsiBuy() != null ? strategy.getRsiBuy() : DecimalUtils.of(30);
        BigDecimal sell = strategy != null && strategy.getRsiSell() != null ? strategy.getRsiSell() : DecimalUtils.of(70);
        final RsiIndicator rsi = new RsiIndicator(klineMap, period);
        final Rule entry = edge(new CrossedDownIndicatorRule(rsi, buy), klineMap);
        final Rule exit = edge(new CrossedUpIndicatorRule(rsi, sell), klineMap);
        RuleBasedTradingStrategy tradingStrategy = new RuleBasedTradingStrategy("RSI Strategy", entry, exit, config);

        Map<String, Map<Long, BigDecimal>> charts = new LinkedHashMap<String, Map<Long, BigDecimal>>();
        charts.put("RSI " + period, rsi.getResultMap());
        ReportParams params = sizeParams(strategy, config);
        params.setRsiPeriod(period);
        params.setRsiBuy(buy);
        params.setRsiSell(sell);
        return new CompiledStrategy("RSI", tradingStrategy, charts, params, new Runnable() {
            @Override
            public void run() {
                rsi.refresh();
                entry.refresh();
                exit.refresh();
            }
        });
    }
}
