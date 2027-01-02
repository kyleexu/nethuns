package com.gantenx.nethuns.backtest;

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
import com.gantenx.nethuns.strategy.StrategyPercents;

public final class StrategyCompiler {

    private StrategyCompiler() {}

    public static CompiledStrategy compile(BacktestRequest request, Map<Long, Candle> klineMap,
            ExecutorConfig config) {
        if (request == null || !request.hasRuleSpec()) {
            return compileDefaultRsi(request, klineMap, config);
        }
        if (request.getEntry() == null || request.getExit() == null) {
            throw new IllegalArgumentException("entry and exit rules are required");
        }

        IndicatorBook book = new IndicatorBook(klineMap);
        List<IndicatorSpec> specs = request.getIndicators() == null ? new ArrayList<IndicatorSpec>()
                : request.getIndicators();
        for (IndicatorSpec spec : specs) {
            book.add(spec);
        }

        Rule entry = compileSignal(book, request.getEntry(), klineMap);
        Rule exit = compileSignal(book, request.getExit(), klineMap);
        String name = compiledName(request);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy(name, entry, exit, config);

        ReportParams params = sizeParams(request, config);
        params.setIndicators(specs);
        params.setEntry(request.getEntry());
        params.setExit(request.getExit());
        return new CompiledStrategy(name, strategy, book.chartSeries(), params, refreshRules(book, entry, exit));
    }

    public static void applyRiskAndSize(BacktestRequest request, ExecutorConfig config) {
        if (request == null || config == null) {
            return;
        }
        if (request.getStopLossPct() != null && DecimalUtils.gt(request.getStopLossPct(), DecimalUtils.ZERO)) {
            config.setStopLossPercentage(request.getStopLossPct());
        }
        if (request.getTakeProfitPct() != null && DecimalUtils.gt(request.getTakeProfitPct(), DecimalUtils.ZERO)) {
            config.setTakeProfitPercentage(request.getTakeProfitPct());
        }
        if (request.getTrailStopPct() != null && DecimalUtils.gt(request.getTrailStopPct(), DecimalUtils.ZERO)) {
            config.setTrailStopPercentage(request.getTrailStopPct());
        }
        config.setDefaultBuyProportion(proportionOrDefault(request.getBuyPct()));
        BigDecimal addPct = request.getAddPct() != null ? request.getAddPct() : request.getBuyPct();
        config.setDefaultAddProportion(proportionOrDefault(addPct));
        config.setDefaultSellProportion(proportionOrDefault(request.getSellPct()));
        config.setMaxPositionPercentage(request.getMaxPositionPct() == null ? DecimalUtils.HUNDRED
                : StrategyPercents.sizeOrDefault(request.getMaxPositionPct(), "maxPositionPct"));
    }

    private static Proportion proportionOrDefault(BigDecimal pct) {
        if (pct == null) {
            return Proportion.PROPORTION_OF_100;
        }
        return StrategyPercents.proportion(pct);
    }

    private static ReportParams sizeParams(BacktestRequest request, ExecutorConfig config) {
        ReportParams params = new ReportParams();
        params.setStopLossPct(config.getStopLossPercentage());
        params.setTakeProfitPct(config.getTakeProfitPercentage());
        params.setTrailStopPct(config.getTrailStopPercentage());
        params.setBuyPct(DecimalUtils.of(config.getDefaultBuyProportion().getValue()));
        params.setAddPct(DecimalUtils.of(config.getDefaultAddProportion().getValue()));
        params.setSellPct(DecimalUtils.of(config.getDefaultSellProportion().getValue()));
        params.setMaxPositionPct(config.getMaxPositionPercentage());
        if (request != null && request.getStrategyId() != null) {
            params.setStrategyId(request.getStrategyId());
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

    private static String compiledName(BacktestRequest request) {
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            return request.getStrategyName().trim();
        }
        if (request.getStrategy() == null || request.getStrategy().trim().isEmpty()
                || "RSI".equalsIgnoreCase(request.getStrategy())) {
            return "RULES";
        }
        return request.getStrategy().trim();
    }

    private static CompiledStrategy compileDefaultRsi(BacktestRequest request, Map<Long, Candle> klineMap,
            ExecutorConfig config) {
        int period = request != null && request.getRsiPeriod() != null ? request.getRsiPeriod() : Constants.RSI_PERIOD;
        BigDecimal buy = request != null && request.getRsiBuy() != null ? request.getRsiBuy() : DecimalUtils.of(30);
        BigDecimal sell = request != null && request.getRsiSell() != null ? request.getRsiSell() : DecimalUtils.of(70);
        final RsiIndicator rsi = new RsiIndicator(klineMap, period);
        final Rule entry = edge(new CrossedDownIndicatorRule(rsi, buy), klineMap);
        final Rule exit = edge(new CrossedUpIndicatorRule(rsi, sell), klineMap);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("RSI Strategy", entry, exit, config);

        Map<String, Map<Long, BigDecimal>> charts = new LinkedHashMap<String, Map<Long, BigDecimal>>();
        charts.put("RSI " + period, rsi.getResultMap());
        ReportParams params = sizeParams(request, config);
        params.setRsiPeriod(period);
        params.setRsiBuy(buy);
        params.setRsiSell(sell);
        return new CompiledStrategy("RSI", strategy, charts, params, new Runnable() {
            @Override
            public void run() {
                rsi.refresh();
                entry.refresh();
                exit.refresh();
            }
        });
    }
}
