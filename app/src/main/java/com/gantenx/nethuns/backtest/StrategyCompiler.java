package com.gantenx.nethuns.backtest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.AtrIndicator;
import com.gantenx.nethuns.engine.indicator.BollingerBandsIndicator;
import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.EmaIndicator;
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
import com.gantenx.nethuns.engine.rule.Rule;
import com.gantenx.nethuns.engine.rule.UnderIndicatorRule;
import com.gantenx.nethuns.engine.rule.UnderOrEqualIndicatorRule;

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

        Rule entry = book.compileRule(request.getEntry());
        Rule exit = book.compileRule(request.getExit());
        String name = compiledName(request);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy(name, entry, exit, config);

        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("indicators", specs);
        params.put("entry", request.getEntry());
        params.put("exit", request.getExit());
        params.put("stopLossPct", config.getStopLossPercentage());
        params.put("takeProfitPct", config.getTakeProfitPercentage());
        return new CompiledStrategy(name, strategy, book.chartSeries(), params);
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
        double buy = request != null && request.getRsiBuy() != null ? request.getRsiBuy() : 30.0;
        double sell = request != null && request.getRsiSell() != null ? request.getRsiSell() : 70.0;
        RsiIndicator rsi = new RsiIndicator(klineMap, period);
        Rule entry = new CrossedDownIndicatorRule(rsi, buy);
        Rule exit = new CrossedUpIndicatorRule(rsi, sell);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("RSI Strategy", entry, exit, config);

        Map<String, Map<Long, Double>> charts = new LinkedHashMap<String, Map<Long, Double>>();
        charts.put("RSI " + period, rsi.getResultMap());
        Map<String, Object> params = new LinkedHashMap<String, Object>();
        params.put("rsiPeriod", period);
        params.put("rsiBuy", buy);
        params.put("rsiSell", sell);
        params.put("stopLossPct", config.getStopLossPercentage());
        params.put("takeProfitPct", config.getTakeProfitPercentage());
        return new CompiledStrategy("RSI", strategy, charts, params);
    }

    private static final class IndicatorBook {
        private final Map<Long, Candle> klineMap;
        private final Map<String, Indicator<Double>> indicators = new LinkedHashMap<String, Indicator<Double>>();
        private final Map<String, String> chartNames = new LinkedHashMap<String, String>();

        IndicatorBook(Map<Long, Candle> klineMap) {
            this.klineMap = klineMap;
            registerPrice("open", PriceSource.OPEN, "OPEN");
            registerPrice("high", PriceSource.HIGH, "HIGH");
            registerPrice("low", PriceSource.LOW, "LOW");
            registerPrice("close", PriceSource.CLOSE, "CLOSE");
            registerPrice("volume", PriceSource.VOLUME, "VOLUME");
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
                Indicator<Double> source = resolveSeries(spec.getSource());
                Indicator<Double> indicator = "SMA".equals(type) ? new SmaIndicator(source, period)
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
                register(id, macd.getMacdLine(), "MACD");
                register(id + ".signal", macd.getSignalLine(), "MACD signal");
                register(id + ".hist", macd.getHistogram(), "MACD hist");
                registerAlias(id + ".histogram", id + ".hist");
                return;
            }
            if ("BOLL".equals(type) || "BOLLINGER".equals(type)) {
                int period = spec.getPeriod() == null ? 20 : requirePeriod(spec.getPeriod(), "BOLL period");
                double multiplier = spec.getMultiplier() == null ? 2.0 : spec.getMultiplier();
                BollingerBandsIndicator bands = new BollingerBandsIndicator(klineMap, period, multiplier);
                register(id, bands.getMiddle(), "BOLL mid");
                register(id + ".middle", bands.getMiddle(), "BOLL mid");
                register(id + ".upper", bands.getUpper(), "BOLL upper");
                register(id + ".lower", bands.getLower(), "BOLL lower");
                return;
            }
            if ("ATR".equals(type)) {
                int period = spec.getPeriod() == null ? 14 : requirePeriod(spec.getPeriod(), "ATR period");
                register(id, new AtrIndicator(klineMap, period), "ATR " + period);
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
                Indicator<Double> left = resolveOperand(spec.getLeft());
                return "rising".equals(type) ? new IsRisingRule(left) : new IsFallingRule(left);
            }
            Indicator<Double> left = resolveOperand(spec.getLeft());
            Indicator<Double> right = resolveOperand(spec.getRight());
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

        Map<String, Map<Long, Double>> chartSeries() {
            Map<String, Map<Long, Double>> charts = new LinkedHashMap<String, Map<Long, Double>>();
            for (Map.Entry<String, String> entry : chartNames.entrySet()) {
                String id = entry.getKey();
                if (isBuiltinPrice(id) || id.endsWith(".middle") || id.endsWith(".histogram")) {
                    continue;
                }
                Indicator<Double> indicator = indicators.get(id);
                charts.put(entry.getValue() + " · " + id, resultMap(indicator));
            }
            return charts;
        }

        private void registerPrice(String id, PriceSource source, String chartName) {
            register(id, new PriceIndicator(klineMap, source), chartName);
        }

        private void register(String id, Indicator<Double> indicator, String chartName) {
            if (indicators.containsKey(id)) {
                throw new IllegalArgumentException("duplicate indicator id: " + id);
            }
            indicators.put(id, indicator);
            chartNames.put(id, chartName);
        }

        private void registerAlias(String alias, String target) {
            Indicator<Double> indicator = indicators.get(target);
            if (indicator == null) {
                throw new IllegalArgumentException("unknown indicator: " + target);
            }
            indicators.put(alias, indicator);
        }

        private Indicator<Double> resolveSeries(String source) {
            if (source == null || source.trim().isEmpty()) {
                return indicators.get("close");
            }
            return resolveOperand(source.trim());
        }

        private Indicator<Double> resolveOperand(Object raw) {
            if (raw == null) {
                throw new IllegalArgumentException("rule operand is required");
            }
            if (raw instanceof Number) {
                return new ConstantIndicator<Double>(klineMap, ((Number) raw).doubleValue());
            }
            String text = String.valueOf(raw).trim();
            if (text.isEmpty()) {
                throw new IllegalArgumentException("rule operand is required");
            }
            try {
                return new ConstantIndicator<Double>(klineMap, Double.valueOf(text));
            } catch (NumberFormatException ignored) {
                // Continue as an indicator reference.
            }
            Indicator<Double> indicator = indicators.get(text);
            if (indicator == null) {
                indicator = indicators.get(text.toLowerCase(Locale.ROOT));
            }
            if (indicator == null) {
                throw new IllegalArgumentException("unknown indicator: " + text);
            }
            return indicator;
        }

        private static Map<Long, Double> resultMap(Indicator<Double> indicator) {
            if (indicator instanceof AbstractIndicator) {
                @SuppressWarnings("unchecked")
                Map<Long, Double> values = ((AbstractIndicator<Double>) indicator).getResultMap();
                return values == null ? new LinkedHashMap<Long, Double>() : values;
            }
            Map<Long, Double> values = new LinkedHashMap<Long, Double>();
            for (Long timestamp : indicator.getKlineMap().keySet()) {
                Double value = indicator.getValue(timestamp);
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
