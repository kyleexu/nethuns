package com.gantenx.nethuns.strategy.service;

import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.AdxIndicator;
import com.gantenx.nethuns.engine.indicator.AtrIndicator;
import com.gantenx.nethuns.engine.indicator.BollingerBandsIndicator;
import com.gantenx.nethuns.engine.indicator.CciIndicator;
import com.gantenx.nethuns.engine.indicator.ConstantIndicator;
import com.gantenx.nethuns.engine.indicator.DonchianIndicator;
import com.gantenx.nethuns.engine.indicator.EmaIndicator;
import com.gantenx.nethuns.engine.indicator.FormulaIndicator;
import com.gantenx.nethuns.engine.indicator.KdjIndicator;
import com.gantenx.nethuns.engine.indicator.MacdIndicator;
import com.gantenx.nethuns.engine.indicator.ObvIndicator;
import com.gantenx.nethuns.engine.indicator.PriceIndicator;
import com.gantenx.nethuns.engine.indicator.PriceSource;
import com.gantenx.nethuns.engine.indicator.RocIndicator;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.indicator.SmaIndicator;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/**
 * Registers strategy indicators and resolves rule operands against that book.
 * Rule compilation stays in {@link RuleCompiler}.
 */
final class IndicatorBook {
    private final Map<Long, Candle> klineMap;
    private final Map<String, Indicator<BigDecimal>> indicators = new LinkedHashMap<String, Indicator<BigDecimal>>();
    private final Map<String, String> chartNames = new LinkedHashMap<String, String>();
    private final List<MacdIndicator> macds = new ArrayList<MacdIndicator>();
    private final List<BollingerBandsIndicator> bands = new ArrayList<BollingerBandsIndicator>();
    private final List<DonchianIndicator> donchians = new ArrayList<DonchianIndicator>();
    private final List<KdjIndicator> kdjs = new ArrayList<KdjIndicator>();
    private final List<AdxIndicator> adxs = new ArrayList<AdxIndicator>();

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
        for (DonchianIndicator donchian : donchians) {
            donchian.refresh();
        }
        for (KdjIndicator kdj : kdjs) {
            kdj.refresh();
        }
        for (AdxIndicator adx : adxs) {
            adx.refresh();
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
        if ("DONCHIAN".equals(type)) {
            int period = spec.getPeriod() == null ? 20 : requirePeriod(spec.getPeriod(), "DONCHIAN period");
            DonchianIndicator donchian = new DonchianIndicator(klineMap, period);
            donchians.add(donchian);
            String line = lineOf(spec);
            if ("low".equals(line)) {
                register(id, donchian.getLow(), "DONCHIAN low");
                return;
            }
            if ("high".equals(line)) {
                register(id, donchian.getHigh(), "DONCHIAN high");
                return;
            }
            register(id, donchian.getHigh(), "DONCHIAN high");
            register(id + ".low", donchian.getLow(), "DONCHIAN low");
            return;
        }
        if ("KDJ".equals(type)) {
            int period = spec.getPeriod() == null ? 9 : requirePeriod(spec.getPeriod(), "KDJ period");
            int kPeriod = spec.getFast() == null ? 3 : requirePeriod(spec.getFast(), "KDJ K");
            int dPeriod = spec.getSlow() == null ? 3 : requirePeriod(spec.getSlow(), "KDJ D");
            KdjIndicator kdj = new KdjIndicator(klineMap, period, kPeriod, dPeriod);
            kdjs.add(kdj);
            String line = lineOf(spec);
            if ("d".equals(line)) {
                register(id, kdj.getD(), "KDJ D");
                return;
            }
            if ("j".equals(line)) {
                register(id, kdj.getJ(), "KDJ J");
                return;
            }
            if ("k".equals(line)) {
                register(id, kdj.getK(), "KDJ K");
                return;
            }
            register(id, kdj.getK(), "KDJ K");
            register(id + ".d", kdj.getD(), "KDJ D");
            register(id + ".j", kdj.getJ(), "KDJ J");
            return;
        }
        if ("ROC".equals(type)) {
            int period = spec.getPeriod() == null ? 12 : requirePeriod(spec.getPeriod(), "ROC period");
            register(id, new RocIndicator(klineMap, period), "ROC " + period);
            return;
        }
        if ("CCI".equals(type)) {
            int period = spec.getPeriod() == null ? 20 : requirePeriod(spec.getPeriod(), "CCI period");
            register(id, new CciIndicator(klineMap, period), "CCI " + period);
            return;
        }
        if ("OBV".equals(type)) {
            register(id, new ObvIndicator(klineMap), "OBV");
            return;
        }
        if ("ADX".equals(type)) {
            int period = spec.getPeriod() == null ? 14 : requirePeriod(spec.getPeriod(), "ADX period");
            AdxIndicator adx = new AdxIndicator(klineMap, period);
            adxs.add(adx);
            String line = lineOf(spec);
            if ("plus".equals(line)) {
                register(id, adx.getPlusDi(), "ADX +DI");
                return;
            }
            if ("minus".equals(line)) {
                register(id, adx.getMinusDi(), "ADX -DI");
                return;
            }
            if ("adx".equals(line)) {
                register(id, adx.getAdx(), "ADX");
                return;
            }
            register(id, adx.getAdx(), "ADX");
            register(id + ".plus", adx.getPlusDi(), "ADX +DI");
            register(id + ".minus", adx.getMinusDi(), "ADX -DI");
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

    Indicator<BigDecimal> resolveOperand(Object raw) {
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

    private static String lineOf(IndicatorSpec spec) {
        return spec.getLine() == null ? "" : spec.getLine().trim().toLowerCase(Locale.ROOT);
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
