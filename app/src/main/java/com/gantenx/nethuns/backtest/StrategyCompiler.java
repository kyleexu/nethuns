package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.AtrIndicator;
import com.gantenx.nethuns.engine.indicator.BollingerBandsIndicator;
import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.EmaIndicator;
import com.gantenx.nethuns.engine.indicator.FormulaIndicator;
import com.gantenx.nethuns.engine.indicator.MacdIndicator;
import com.gantenx.nethuns.engine.indicator.PriceIndicator;
import com.gantenx.nethuns.engine.indicator.PriceSource;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.indicator.SmaIndicator;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.engine.rule.IsFallingRule;
import com.gantenx.nethuns.engine.rule.IsRisingRule;
import com.gantenx.nethuns.engine.rule.OverIndicatorRule;
import com.gantenx.nethuns.engine.rule.OverOrEqualIndicatorRule;
import com.gantenx.nethuns.engine.rule.RisingEdgeRule;
import com.gantenx.nethuns.engine.rule.Rule;
import com.gantenx.nethuns.engine.rule.UnderIndicatorRule;
import com.gantenx.nethuns.engine.rule.UnderOrEqualIndicatorRule;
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
        return edge(book.compileRule(spec), klineMap);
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

    private static final class IndicatorBook {
        private final Map<Long, Candle> klineMap;
        private final Map<String, Indicator<BigDecimal>> indicators = new LinkedHashMap<String, Indicator<BigDecimal>>();
        private final Map<String, String> chartNames = new LinkedHashMap<String, String>();
        private final List<MacdIndicator> macds = new ArrayList<MacdIndicator>();
        private final List<BollingerBandsIndicator> bands = new ArrayList<BollingerBandsIndicator>();

        IndicatorBook(Map<Long, Candle> klineMap) {
            this.klineMap = klineMap;
            registerPrice("open", PriceSource.OPEN, "OPEN");
            registerPrice("high", PriceSource.HIGH, "HIGH");
            registerPrice("low", PriceSource.LOW, "LOW");
            registerPrice("close", PriceSource.CLOSE, "CLOSE");
            registerPrice("volume", PriceSource.VOLUME, "VOLUME");
        }

        void refresh() {
            for (MacdIndicator macd : macds) {
                macd.refresh();
            }
            for (BollingerBandsIndicator band : bands) {
                band.refresh();
            }
            for (Indicator<BigDecimal> indicator : indicators.values()) {
                indicator.refresh();
            }
        }

        void add(IndicatorSpec spec) {
            if (spec == null) {
                throw new IllegalArgumentException("indicator is required");
            }
            String id = requireId(spec.getId());
            if (indicators.containsKey(id)) {
                throw new IllegalArgumentException("duplicate indicator id: " + id);
            }
            String type = spec.getType() == null ? "" : spec.getType().trim().toUpperCase(Locale.ROOT);
            if ("PRICE".equals(type)) {
                PriceSource source = priceSource(spec.getSource() == null ? spec.getLine() : spec.getSource());
                register(id, new PriceIndicator(klineMap, source), id.toUpperCase(Locale.ROOT));
                return;
            }
            if ("SMA".equals(type) || "EMA".equals(type)) {
                int period = requirePeriod(spec.getPeriod(), type + " period");
                Indicator<BigDecimal> source = resolveSeries(spec.getSource());
                Indicator<BigDecimal> indicator = "SMA".equals(type) ? new SmaIndicator(source, period)
                        : new EmaIndicator(source, period);
                register(id, indicator, type + " " + period);
                return;
            }
            if ("RSI".equals(type)) {
                int period = spec.getPeriod() == null ? 14 : requirePeriod(spec.getPeriod(), "RSI period");
                register(id, new RsiIndicator(klineMap, period), "RSI " + period);
                return;
            }
            if ("MACD".equals(type)) {
                int fast = spec.getFast() == null ? 12 : requirePeriod(spec.getFast(), "MACD fast");
                int slow = spec.getSlow() == null ? 26 : requirePeriod(spec.getSlow(), "MACD slow");
                int signal = spec.getSignal() == null ? 9 : requirePeriod(spec.getSignal(), "MACD signal");
                MacdIndicator macd = new MacdIndicator(klineMap, fast, slow, signal);
                macds.add(macd);
                String line = spec.getLine() == null ? "" : spec.getLine().trim().toLowerCase(Locale.ROOT);
                if ("signal".equals(line)) {
                    register(id, macd.getSignalLine(), "MACD signal");
                    return;
                }
                if ("hist".equals(line) || "histogram".equals(line)) {
                    register(id, macd.getHistogram(), "MACD hist");
                    return;
                }
                if ("macd".equals(line)) {
                    register(id, macd.getMacdLine(), "MACD");
                    return;
                }
                register(id, macd.getMacdLine(), "MACD");
                register(id + ".signal", macd.getSignalLine(), "MACD signal");
                register(id + ".hist", macd.getHistogram(), "MACD hist");
                registerAlias(id + ".histogram", id + ".hist");
                return;
            }
            if ("BOLL".equals(type) || "BOLLINGER".equals(type)) {
                int period = spec.getPeriod() == null ? 20 : requirePeriod(spec.getPeriod(), "BOLL period");
                BigDecimal multiplier = spec.getMultiplier() == null ? DecimalUtils.TWO : spec.getMultiplier();
                BollingerBandsIndicator boll = new BollingerBandsIndicator(klineMap, period, multiplier);
                bands.add(boll);
                String line = spec.getLine() == null ? "" : spec.getLine().trim().toLowerCase(Locale.ROOT);
                if ("upper".equals(line)) {
                    register(id, boll.getUpper(), "BOLL upper");
                    return;
                }
                if ("lower".equals(line)) {
                    register(id, boll.getLower(), "BOLL lower");
                    return;
                }
                if ("middle".equals(line) || "mid".equals(line)) {
                    register(id, boll.getMiddle(), "BOLL mid");
                    return;
                }
                register(id, boll.getMiddle(), "BOLL mid");
                register(id + ".middle", boll.getMiddle(), "BOLL mid");
                register(id + ".upper", boll.getUpper(), "BOLL upper");
                register(id + ".lower", boll.getLower(), "BOLL lower");
                return;
            }
            if ("ATR".equals(type)) {
                int period = spec.getPeriod() == null ? 14 : requirePeriod(spec.getPeriod(), "ATR period");
                register(id, new AtrIndicator(klineMap, period), "ATR " + period);
                return;
            }
            if ("FORMULA".equals(type)) {
                final IndicatorBook book = this;
                FormulaIndicator formula = new FormulaIndicator(klineMap, spec.getFormula(), new FormulaIndicator.Lookup() {
                    @Override
                    public Indicator<BigDecimal> find(String name) {
                        Indicator<BigDecimal> indicator = book.indicators.get(name);
                        if (indicator == null) {
                            indicator = book.indicators.get(name.toLowerCase(Locale.ROOT));
                        }
                        return indicator;
                    }
                });
                String chartName = spec.getName() == null || spec.getName().trim().isEmpty() ? id : spec.getName().trim();
                register(id, formula, chartName);
                return;
            }
            throw new IllegalArgumentException("unsupported indicator type: " + spec.getType());
        }

        Rule compileRule(RuleSpec spec) {
            if (spec == null) {
                throw new IllegalArgumentException("rule is required");
            }
            if (spec.getOp() != null && !spec.getOp().trim().isEmpty()) {
                String op = spec.getOp().trim().toLowerCase(Locale.ROOT);
                if ("not".equals(op)) {
                    return compileRule(spec.getRule()).negation();
                }
                List<RuleSpec> children = spec.getRules();
                if (children == null || children.isEmpty()) {
                    throw new IllegalArgumentException("rule group needs at least one condition");
                }
                Rule combined = compileRule(children.get(0));
                for (int i = 1; i < children.size(); i++) {
                    Rule next = compileRule(children.get(i));
                    if ("all".equals(op) || "and".equals(op)) {
                        combined = combined.and(next);
                    } else if ("any".equals(op) || "or".equals(op)) {
                        combined = combined.or(next);
                    } else {
                        throw new IllegalArgumentException("unsupported rule op: " + spec.getOp());
                    }
                }
                return combined;
            }
            String type = spec.getType() == null ? "" : spec.getType().trim().toLowerCase(Locale.ROOT);
            if ("rising".equals(type) || "falling".equals(type)) {
                Indicator<BigDecimal> left = resolveOperand(spec.getLeft());
                return "rising".equals(type) ? new IsRisingRule(left) : new IsFallingRule(left);
            }
            Indicator<BigDecimal> left = resolveOperand(spec.getLeft());
            Indicator<BigDecimal> right = resolveOperand(spec.getRight());
            if ("crossup".equals(type) || "cross_up".equals(type)) {
                return new CrossedUpIndicatorRule(left, right);
            }
            if ("crossdown".equals(type) || "cross_down".equals(type)) {
                return new CrossedDownIndicatorRule(left, right);
            }
            if ("gt".equals(type) || "over".equals(type)) {
                return new OverIndicatorRule(left, right);
            }
            if ("lt".equals(type) || "under".equals(type)) {
                return new UnderIndicatorRule(left, right);
            }
            if ("gte".equals(type)) {
                return new OverOrEqualIndicatorRule(left, right);
            }
            if ("lte".equals(type)) {
                return new UnderOrEqualIndicatorRule(left, right);
            }
            throw new IllegalArgumentException("unsupported rule type: " + spec.getType());
        }

        Map<String, Map<Long, BigDecimal>> chartSeries() {
            Map<String, Map<Long, BigDecimal>> charts = new LinkedHashMap<String, Map<Long, BigDecimal>>();
            for (Map.Entry<String, String> entry : chartNames.entrySet()) {
                String id = entry.getKey();
                if (isBuiltinPrice(id) || id.endsWith(".middle") || id.endsWith(".histogram")) {
                    continue;
                }
                Indicator<BigDecimal> indicator = indicators.get(id);
                charts.put(entry.getValue() + " · " + id, resultMap(indicator));
            }
            return charts;
        }

        private void registerPrice(String id, PriceSource source, String chartName) {
            register(id, new PriceIndicator(klineMap, source), chartName);
        }

        private void register(String id, Indicator<BigDecimal> indicator, String chartName) {
            if (indicators.containsKey(id)) {
                throw new IllegalArgumentException("duplicate indicator id: " + id);
            }
            indicators.put(id, indicator);
            chartNames.put(id, chartName);
        }

        private void registerAlias(String alias, String target) {
            Indicator<BigDecimal> indicator = indicators.get(target);
            if (indicator == null) {
                throw new IllegalArgumentException("unknown indicator: " + target);
            }
            indicators.put(alias, indicator);
        }

        private Indicator<BigDecimal> resolveSeries(String source) {
            if (source == null || source.trim().isEmpty()) {
                return indicators.get("close");
            }
            return resolveOperand(source.trim());
        }

        private Indicator<BigDecimal> resolveOperand(Object raw) {
            if (raw == null) {
                throw new IllegalArgumentException("rule operand is required");
            }
            if (raw instanceof Number) {
                return new ConstantIndicator<BigDecimal>(klineMap, DecimalUtils.of((Number) raw));
            }
            String text = String.valueOf(raw).trim();
            if (text.isEmpty()) {
                throw new IllegalArgumentException("rule operand is required");
            }
            try {
                return new ConstantIndicator<BigDecimal>(klineMap, DecimalUtils.of(text));
            } catch (NumberFormatException ignored) {
                // Continue as an indicator reference.
            }
            Indicator<BigDecimal> indicator = indicators.get(text);
            if (indicator == null) {
                indicator = indicators.get(text.toLowerCase(Locale.ROOT));
            }
            if (indicator == null) {
                throw new IllegalArgumentException("unknown indicator: " + text);
            }
            return indicator;
        }

        private static Map<Long, BigDecimal> resultMap(Indicator<BigDecimal> indicator) {
            if (indicator instanceof AbstractIndicator) {
                @SuppressWarnings("unchecked")
                Map<Long, BigDecimal> values = ((AbstractIndicator<BigDecimal>) indicator).getResultMap();
                return values == null ? new LinkedHashMap<Long, BigDecimal>() : values;
            }
            Map<Long, BigDecimal> values = new LinkedHashMap<Long, BigDecimal>();
            for (Long timestamp : indicator.getKlineMap().keySet()) {
                BigDecimal value = indicator.getValue(timestamp);
                if (value != null) {
                    values.put(timestamp, value);
                }
            }
            return values;
        }

        private static String requireId(String raw) {
            if (raw == null || raw.trim().isEmpty()) {
                throw new IllegalArgumentException("indicator id is required");
            }
            String id = raw.trim();
            if (!id.matches("[A-Za-z][A-Za-z0-9_]*")) {
                throw new IllegalArgumentException("indicator id must start with a letter");
            }
            if (isBuiltinPrice(id.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("indicator id is reserved: " + id);
            }
            return id;
        }

        private static int requirePeriod(Integer period, String label) {
            if (period == null || period < 1) {
                throw new IllegalArgumentException(label + " must be >= 1");
            }
            return period;
        }

        private static PriceSource priceSource(String raw) {
            if (raw == null || raw.trim().isEmpty()) {
                return PriceSource.CLOSE;
            }
            try {
                return PriceSource.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("unsupported price source: " + raw);
            }
        }

        private static boolean isBuiltinPrice(String id) {
            return "open".equals(id) || "high".equals(id) || "low".equals(id) || "close".equals(id)
                    || "volume".equals(id);
        }
    }
}
