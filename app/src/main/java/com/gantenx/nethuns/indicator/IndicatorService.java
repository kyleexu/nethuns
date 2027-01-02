package com.gantenx.nethuns.indicator;

import com.gantenx.nethuns.model.indicator.IndicatorChart;
import com.gantenx.nethuns.model.indicator.IndicatorCheck;
import com.gantenx.nethuns.model.indicator.IndicatorInput;
import com.gantenx.nethuns.model.indicator.IndicatorUsage;
import com.gantenx.nethuns.model.indicator.IndicatorWriteRequest;
import com.gantenx.nethuns.model.indicator.NamedItem;
import com.gantenx.nethuns.model.indicator.SavedIndicator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.PostConstruct;

import com.gantenx.nethuns.job.JobDates;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.strategy.model.RuleSpec;
import com.gantenx.nethuns.strategy.service.StrategyCompiler;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.model.IndicatorPoint;
import com.gantenx.nethuns.commons.model.IndicatorSeries;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.strategy.model.SavedStrategy;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import com.gantenx.nethuns.commons.IndicatorNotFoundException;

@Service
@DependsOn("indicatorCache")
public class IndicatorService {

    private final IndicatorCache indicators;
    private final StrategyService strategies;
    private final MarketData marketData;
    private final SymbolCatalog symbols;

    public IndicatorService(IndicatorCache indicators, StrategyService strategies, MarketData marketData,
            SymbolCatalog symbols) {
        this.indicators = indicators;
        this.strategies = strategies;
        this.marketData = marketData;
        this.symbols = symbols;
    }

    @PostConstruct
    public void ensureBuiltins() {
        seed("syssma20", "SMA(20)", "SMA", null, 20, null, null, null, null, null);
        seed("sysema20", "EMA(20)", "EMA", "close", 20, null, null, null, null, null);
        seed("sysboll20", "BOLL(20,2) 中轨", "BOLL", null, 20, null, null, null, DecimalUtils.TWO, "middle");
        seed("sysbollupper", "BOLL(20,2) 上轨", "BOLL", null, 20, null, null, null, DecimalUtils.TWO, "upper");
        seed("sysbolllower", "BOLL(20,2) 下轨", "BOLL", null, 20, null, null, null, DecimalUtils.TWO, "lower");
        seed("sysrsi14", "RSI(14)", "RSI", null, 14, null, null, null, null, null);
        seed("sysmacd", "MACD(12,26,9)", "MACD", null, null, 12, 26, 9, null, "macd");
        seed("sysmacdsignal", "MACD(12,26,9) 信号线", "MACD", null, null, 12, 26, 9, null, "signal");
        seed("sysmacdhist", "MACD(12,26,9) 柱", "MACD", null, null, 12, 26, 9, null, "hist");
        seed("sysatr14", "ATR(14)", "ATR", null, 14, null, null, null, null, null);
        seed("sysdonchhigh20", "区间最高(20)", "DONCHIAN", null, 20, null, null, null, null, "high");
        seed("sysdonchlow20", "区间最低(20)", "DONCHIAN", null, 20, null, null, null, null, "low");
        seed("syskdjk", "KDJ(9,3,3) K", "KDJ", null, 9, 3, 3, null, null, "k");
        seed("syskdjd", "KDJ(9,3,3) D", "KDJ", null, 9, 3, 3, null, null, "d");
        seed("syskdjj", "KDJ(9,3,3) J", "KDJ", null, 9, 3, 3, null, null, "j");
        seed("sysroc12", "变动率(12)", "ROC", null, 12, null, null, null, null, null);
        seed("syscci20", "CCI(20)", "CCI", null, 20, null, null, null, null, null);
        seed("sysobv", "OBV", "OBV", null, null, null, null, null, null, null);
        seed("sysadx14", "ADX(14)", "ADX", null, 14, null, null, null, null, "adx");
        seed("sysadxplus14", "+DI(14)", "ADX", null, 14, null, null, null, null, "plus");
        seed("sysadxminus14", "-DI(14)", "ADX", null, 14, null, null, null, null, "minus");
    }

    public List<SavedIndicator> list() {
        return indicators.list();
    }

    public SavedIndicator get(String id) {
        SavedIndicator indicator = indicators.find(id);
        if (indicator == null) {
            throw new IndicatorNotFoundException("indicator not found");
        }
        return indicator;
    }

    public SavedIndicator create(IndicatorWriteRequest request) {
        SavedIndicator indicator = fromRequest(request, null);
        long now = System.currentTimeMillis();
        indicator.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        indicator.setCreatedAt(now);
        indicator.setUpdatedAt(now);
        validate(indicator);
        indicators.insert(indicator);
        return indicators.find(indicator.getId());
    }

    public SavedIndicator update(String id, IndicatorWriteRequest request) {
        SavedIndicator existing = get(id);
        SavedIndicator indicator = fromRequest(request, id);
        indicator.setId(existing.getId());
        indicator.setCreatedAt(existing.getCreatedAt());
        indicator.setUpdatedAt(System.currentTimeMillis());
        validate(indicator);
        indicators.update(indicator);
        return indicators.find(indicator.getId());
    }

    public IndicatorCheck check(IndicatorWriteRequest request, String selfId) {
        String id = selfId == null ? "" : selfId.trim();
        SavedIndicator indicator = fromRequest(request, id.isEmpty() ? null : id);
        if (!id.isEmpty()) {
            SavedIndicator existing = get(id);
            indicator.setId(existing.getId());
            indicator.setBuiltin(existing.isBuiltin());
        }
        validate(indicator);
        List<IndicatorSpec> specs = grounded(indicator);
        IndicatorCheck body = new IndicatorCheck();
        body.setOk(true);
        body.setRaw(rawGrounding(specs));
        return body;
    }

    public IndicatorUsage usage(String id) {
        get(id);
        IndicatorUsage body = new IndicatorUsage();
        body.setStrategies(strategyUsers(id));
        body.setIndicators(indicatorUsers(id));
        return body;
    }

    public void delete(String id) {
        SavedIndicator existing = get(id);
        if (existing.isBuiltin()) {
            throw new IllegalArgumentException("builtin indicator cannot be deleted");
        }
        List<NamedItem> combos = indicatorUsers(id);
        if (!combos.isEmpty()) {
            throw new IllegalArgumentException("indicator is used by " + combos.get(0).getName());
        }
        List<NamedItem> usedBy = strategyUsers(id);
        if (!usedBy.isEmpty()) {
            throw new IllegalArgumentException("indicator is used by strategy " + usedBy.get(0).getName());
        }
        indicators.delete(id);
    }

    private List<NamedItem> indicatorUsers(String id) {
        List<NamedItem> users = new ArrayList<NamedItem>();
        for (SavedIndicator item : indicators.list()) {
            if (item.getInputs() == null) {
                continue;
            }
            for (IndicatorInput input : item.getInputs()) {
                if (input != null && id.equals(input.getIndicatorId())) {
                    users.add(new NamedItem(item.getId(), item.getName()));
                    break;
                }
            }
        }
        return users;
    }

    private List<NamedItem> strategyUsers(String id) {
        List<NamedItem> users = new ArrayList<NamedItem>();
        for (SavedStrategy strategy : strategies.list()) {
            if (strategy.getIndicators() == null) {
                continue;
            }
            for (IndicatorSpec spec : strategy.getIndicators()) {
                if (spec != null && id.equals(spec.getLibraryId())) {
                    users.add(new NamedItem(strategy.getId(), strategy.getName()));
                    break;
                }
            }
        }
        return users;
    }

    public List<IndicatorChart> series(String rawSymbol, String rawPeriod, String start, String end, String ids) {
        if (ids == null || ids.trim().isEmpty()) {
            return new ArrayList<IndicatorChart>();
        }
        Symbol symbol = symbols.requireMarketSymbol(rawSymbol);
        Period period = symbols.requirePeriod(rawSymbol, rawPeriod);
        long startTs = JobDates.parseDate(start);
        long endTs = JobDates.parseDate(end) + Period.D_1.getMillisecond() - 1L;
        Map<Long, Candle> klines = marketData.getKLineMap(symbol, period, startTs, endTs);
        List<IndicatorChart> rows = new ArrayList<IndicatorChart>();
        for (String id : ids.split(",")) {
            String indicatorId = id.trim();
            if (indicatorId.isEmpty()) {
                continue;
            }
            rows.add(seriesOf(get(indicatorId), klines));
        }
        return rows;
    }

    public List<IndicatorSpec> snapshot(String id) {
        List<IndicatorSpec> specs = new ArrayList<IndicatorSpec>();
        expand(get(id), specs, new LinkedHashSet<String>(), new LinkedHashMap<String, String>(), null);
        return specs;
    }

    private void seed(String id, String name, String type, String source, Integer period, Integer fast, Integer slow,
            Integer signal, BigDecimal multiplier, String line) {
        SavedIndicator existing = indicators.find(id);
        if (existing != null) {
            if (!existing.isBuiltin()) {
                return;
            }
            if (same(existing.getName(), name) && same(existing.getType(), type) && same(existing.getSource(), source)
                    && same(existing.getPeriod(), period) && same(existing.getFast(), fast) && same(existing.getSlow(), slow)
                    && same(existing.getSignal(), signal) && same(existing.getMultiplier(), multiplier)
                    && same(existing.getLine(), line)) {
                return;
            }
            existing.setName(name);
            existing.setKind("RAW");
            existing.setType(type);
            existing.setSource(source);
            existing.setPeriod(period);
            existing.setFast(fast);
            existing.setSlow(slow);
            existing.setSignal(signal);
            existing.setMultiplier(multiplier);
            existing.setLine(line);
            existing.setUpdatedAt(System.currentTimeMillis());
            indicators.update(existing);
            return;
        }
        SavedIndicator indicator = new SavedIndicator();
        indicator.setId(id);
        indicator.setName(name);
        indicator.setKind("RAW");
        indicator.setType(type);
        indicator.setSource(source);
        indicator.setPeriod(period);
        indicator.setFast(fast);
        indicator.setSlow(slow);
        indicator.setSignal(signal);
        indicator.setMultiplier(multiplier);
        indicator.setLine(line);
        indicator.setBuiltin(true);
        long now = System.currentTimeMillis();
        indicator.setCreatedAt(now);
        indicator.setUpdatedAt(now);
        indicators.insert(indicator);
    }

    private IndicatorChart seriesOf(SavedIndicator indicator, Map<Long, Candle> klines) {
        List<IndicatorSpec> specs = snapshot(indicator.getId());
        IndicatorSpec output = specs.get(specs.size() - 1);
        CompiledStrategy strategy = compileIndicator(specs, output, klines);
        strategy.refresh();
        List<IndicatorSeries> lines = new ArrayList<IndicatorSeries>();
        for (Map.Entry<String, Map<Long, BigDecimal>> entry : strategy.getChartIndicators().entrySet()) {
            String seriesId = seriesId(entry.getKey());
            if (output.getLine() != null && !output.getLine().trim().isEmpty()) {
                if (!seriesId.equals(output.getId())) {
                    continue;
                }
            } else if (!seriesId.equals(output.getId()) && !seriesId.startsWith(output.getId() + ".")) {
                continue;
            }
            IndicatorSeries line = new IndicatorSeries();
            line.setName(lineName(indicator, output, seriesId));
            line.setValues(points(entry.getValue()));
            lines.add(line);
        }
        IndicatorChart row = new IndicatorChart();
        row.setId(indicator.getId());
        row.setName(indicator.getName());
        row.setOverlay(overlay(output));
        row.setLines(lines);
        return row;
    }

    private static String seriesId(String chartKey) {
        int split = chartKey.lastIndexOf(" · ");
        return split < 0 ? chartKey : chartKey.substring(split + 3);
    }

    private static String lineName(SavedIndicator indicator, IndicatorSpec output, String seriesId) {
        if (seriesId.endsWith(".signal")) {
            return indicator.getName() + " 信号线";
        }
        if (seriesId.endsWith(".hist")) {
            return indicator.getName() + " 柱";
        }
        if (seriesId.endsWith(".upper")) {
            return indicator.getName() + " 上轨";
        }
        if (seriesId.endsWith(".lower")) {
            return indicator.getName() + " 下轨";
        }
        if (seriesId.endsWith(".low")) {
            return indicator.getName() + " 最低";
        }
        if (seriesId.endsWith(".d")) {
            return indicator.getName() + " D";
        }
        if (seriesId.endsWith(".j")) {
            return indicator.getName() + " J";
        }
        if (seriesId.endsWith(".plus")) {
            return indicator.getName() + " +DI";
        }
        if (seriesId.endsWith(".minus")) {
            return indicator.getName() + " -DI";
        }
        return indicator.getName();
    }

    private static boolean overlay(IndicatorSpec output) {
        String type = output.getType() == null ? "" : output.getType().trim().toUpperCase(Locale.ROOT);
        if ("SMA".equals(type) || "EMA".equals(type) || "BOLL".equals(type) || "BOLLINGER".equals(type)
                || "DONCHIAN".equals(type)) {
            return true;
        }
        if ("PRICE".equals(type)) {
            String source = output.getSource() == null ? "CLOSE" : output.getSource().trim().toUpperCase(Locale.ROOT);
            return !"VOLUME".equals(source);
        }
        return false;
    }

    private static List<IndicatorPoint> points(Map<Long, BigDecimal> values) {
        List<IndicatorPoint> points = new ArrayList<IndicatorPoint>();
        if (values == null) {
            return points;
        }
        for (Map.Entry<Long, BigDecimal> entry : values.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            IndicatorPoint point = new IndicatorPoint();
            point.setT(entry.getKey());
            point.setV(entry.getValue());
            points.add(point);
        }
        return points;
    }

    private SavedIndicator fromRequest(IndicatorWriteRequest request, String selfId) {
        if (request == null) {
            throw new IllegalArgumentException("indicator is required");
        }
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("indicator name is required");
        }
        if (name.length() > 80) {
            throw new IllegalArgumentException("indicator name must be at most 80 characters");
        }
        String kind = request.getKind() == null ? "" : request.getKind().trim().toUpperCase(Locale.ROOT);
        SavedIndicator indicator = new SavedIndicator();
        indicator.setName(name);
        indicator.setKind(kind);
        if ("RAW".equals(kind)) {
            indicator.setType(normalizeType(request.getType()));
            indicator.setSource(request.getSource());
            indicator.setPeriod(request.getPeriod());
            indicator.setFast(request.getFast());
            indicator.setSlow(request.getSlow());
            indicator.setSignal(request.getSignal());
            indicator.setMultiplier(request.getMultiplier());
            indicator.setLine(normalizeLine(indicator.getType(), request.getLine()));
            return indicator;
        }
        if ("COMBO".equals(kind)) {
            String formula = request.getFormula() == null ? "" : request.getFormula().trim();
            if (formula.isEmpty()) {
                throw new IllegalArgumentException("formula is required");
            }
            indicator.setFormula(formula);
            indicator.setInputs(normalizeInputs(request.getInputs(), selfId));
            return indicator;
        }
        throw new IllegalArgumentException("indicator kind must be RAW or COMBO");
    }

    private List<IndicatorInput> normalizeInputs(List<IndicatorInput> inputs, String selfId) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("combo indicator needs at least one input");
        }
        List<IndicatorInput> normalized = new ArrayList<IndicatorInput>();
        Set<String> aliases = new LinkedHashSet<String>();
        for (IndicatorInput input : inputs) {
            if (input == null) {
                throw new IllegalArgumentException("indicator input is required");
            }
            String alias = input.getAlias() == null ? "" : input.getAlias().trim();
            if (!alias.matches("[A-Za-z][A-Za-z0-9_]*")) {
                throw new IllegalArgumentException("input alias must start with a letter");
            }
            String reserved = alias.toLowerCase(Locale.ROOT);
            if ("close".equals(reserved) || "open".equals(reserved) || "high".equals(reserved) || "low".equals(reserved)
                    || "volume".equals(reserved) || "score".equals(reserved)) {
                throw new IllegalArgumentException("input alias is reserved: " + alias);
            }
            if (!aliases.add(alias)) {
                throw new IllegalArgumentException("duplicate input alias: " + alias);
            }
            String indicatorId = input.getIndicatorId() == null ? "" : input.getIndicatorId().trim();
            if (indicatorId.isEmpty()) {
                throw new IllegalArgumentException("input indicator is required");
            }
            if (indicatorId.equals(selfId)) {
                throw new IllegalArgumentException("indicator cannot reference itself");
            }
            get(indicatorId);
            IndicatorInput next = new IndicatorInput();
            next.setAlias(alias);
            next.setIndicatorId(indicatorId);
            normalized.add(next);
        }
        return normalized;
    }

    private CompiledStrategy compileIndicator(List<IndicatorSpec> specs, IndicatorSpec output, Map<Long, Candle> klines) {
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategy("RULES");
        strategy.setIndicators(specs);
        strategy.setEntry(rule(output.getId()));
        strategy.setExit(rule(output.getId()));
        return StrategyCompiler.compile(strategy, klines, ExecutorConfig.defaultConfig());
    }

    private void validate(SavedIndicator indicator) {
        List<IndicatorSpec> specs = grounded(indicator);
        IndicatorSpec output = specs.get(specs.size() - 1);
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategy("RULES");
        strategy.setIndicators(specs);
        strategy.setEntry(rule(output.getId()));
        strategy.setExit(rule(output.getId()));
        StrategyCompiler.compile(strategy, dummyKlines(), ExecutorConfig.defaultConfig());
    }

    private List<IndicatorSpec> grounded(SavedIndicator indicator) {
        List<IndicatorSpec> specs = new ArrayList<IndicatorSpec>();
        expand(indicator, specs, new LinkedHashSet<String>(), new LinkedHashMap<String, String>(), indicator);
        requireRawGrounding(specs);
        return specs;
    }

    private void expand(SavedIndicator indicator, List<IndicatorSpec> specs, Set<String> path, Map<String, String> names,
            SavedIndicator overlay) {
        String id = pathId(indicator);
        if (!path.add(id)) {
            throw cycle(path, id, names);
        }
        names.put(id, indicator.getName() == null ? id : indicator.getName());
        try {
            String outputId = snapshotId(indicator);
            if ("RAW".equals(indicator.getKind())) {
                if (!contains(specs, outputId)) {
                    specs.add(rawSpec(indicator, outputId));
                }
                return;
            }
            if (indicator.getInputs() == null || indicator.getInputs().isEmpty()) {
                throw new IllegalArgumentException("combo indicator needs at least one input");
            }
            Map<String, String> aliases = new LinkedHashMap<String, String>();
            for (IndicatorInput input : indicator.getInputs()) {
                SavedIndicator source = resolve(input.getIndicatorId(), overlay);
                expand(source, specs, path, names, overlay);
                aliases.put(input.getAlias(), snapshotId(source));
            }
            if (!contains(specs, outputId)) {
                IndicatorSpec spec = new IndicatorSpec();
                spec.setId(outputId);
                spec.setType("FORMULA");
                spec.setName(indicator.getName());
                spec.setLibraryId(indicator.getId());
                spec.setFormula(rewrite(indicator.getFormula(), aliases));
                specs.add(spec);
            }
        } finally {
            path.remove(id);
        }
    }

    private static String pathId(SavedIndicator indicator) {
        String id = indicator.getId();
        return id == null || id.trim().isEmpty() ? "__draft__" : id;
    }

    private SavedIndicator resolve(String id, SavedIndicator overlay) {
        if (overlay != null && overlay.getId() != null && overlay.getId().equals(id)) {
            return overlay;
        }
        return get(id);
    }

    private static void requireRawGrounding(List<IndicatorSpec> specs) {
        for (IndicatorSpec spec : specs) {
            String type = spec.getType() == null ? "" : spec.getType().trim().toUpperCase(Locale.ROOT);
            if (!"FORMULA".equals(type)) {
                return;
            }
        }
        throw new IllegalArgumentException("indicator is not grounded in raw indicators");
    }

    private static List<NamedItem> rawGrounding(List<IndicatorSpec> specs) {
        List<NamedItem> raw = new ArrayList<NamedItem>();
        Set<String> seen = new LinkedHashSet<String>();
        for (IndicatorSpec spec : specs) {
            String type = spec.getType() == null ? "" : spec.getType().trim().toUpperCase(Locale.ROOT);
            if ("FORMULA".equals(type)) {
                continue;
            }
            String id = spec.getLibraryId() == null ? spec.getId() : spec.getLibraryId();
            if (id == null || !seen.add(id)) {
                continue;
            }
            raw.add(new NamedItem(id, spec.getName() == null ? id : spec.getName()));
        }
        return raw;
    }

    private static IllegalArgumentException cycle(Set<String> current, String id, Map<String, String> names) {
        List<String> path = new ArrayList<String>();
        boolean started = false;
        for (String item : current) {
            if (!started && item.equals(id)) {
                started = true;
            }
            if (started) {
                path.add(nameOf(item, names));
            }
        }
        path.add(nameOf(id, names));
        return new IllegalArgumentException("indicator reference cycle: " + join(path, " -> "));
    }

    private static String nameOf(String key, Map<String, String> names) {
        String name = names.get(key);
        return name == null || name.trim().isEmpty() ? key : name;
    }

    private static String join(List<String> parts, String separator) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                text.append(separator);
            }
            text.append(parts.get(i));
        }
        return text.toString();
    }

    private static IndicatorSpec rawSpec(SavedIndicator indicator, String outputId) {
        IndicatorSpec spec = new IndicatorSpec();
        spec.setId(outputId);
        spec.setType(indicator.getType());
        spec.setSource(indicator.getSource());
        spec.setPeriod(indicator.getPeriod());
        spec.setFast(indicator.getFast());
        spec.setSlow(indicator.getSlow());
        spec.setSignal(indicator.getSignal());
        spec.setMultiplier(indicator.getMultiplier());
        spec.setLine(indicator.getLine());
        spec.setName(indicator.getName());
        spec.setLibraryId(indicator.getId());
        return spec;
    }

    static String snapshotId(SavedIndicator indicator) {
        if (indicator.getId() == null) {
            return "draft";
        }
        return "n" + indicator.getId();
    }

    static String rewrite(String formula, Map<String, String> aliases) {
        List<String> keys = new ArrayList<String>(aliases.keySet());
        keys.sort((left, right) -> Integer.compare(right.length(), left.length()));
        String rewritten = formula;
        for (String alias : keys) {
            rewritten = rewritten.replaceAll("\\b" + alias + "\\b", aliases.get(alias));
        }
        return rewritten;
    }

    private static boolean contains(List<IndicatorSpec> specs, String id) {
        for (IndicatorSpec spec : specs) {
            if (id.equals(spec.getId())) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(Object left, Object right) {
        if (left instanceof BigDecimal || right instanceof BigDecimal) {
            if (left == null || right == null) {
                return left == right;
            }
            return DecimalUtils.eq((BigDecimal) left, (BigDecimal) right);
        }
        return left == null ? right == null : left.equals(right);
    }

    private static String normalizeLine(String type, String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String line = raw.trim().toLowerCase(Locale.ROOT);
        if ("MACD".equals(type) && ("macd".equals(line) || "signal".equals(line) || "hist".equals(line))) {
            return line;
        }
        if (("BOLL".equals(type) || "BOLLINGER".equals(type))
                && ("middle".equals(line) || "upper".equals(line) || "lower".equals(line))) {
            return line;
        }
        if ("DONCHIAN".equals(type) && ("high".equals(line) || "low".equals(line))) {
            return line;
        }
        if ("KDJ".equals(type) && ("k".equals(line) || "d".equals(line) || "j".equals(line))) {
            return line;
        }
        if ("ADX".equals(type) && ("adx".equals(line) || "plus".equals(line) || "minus".equals(line))) {
            return line;
        }
        throw new IllegalArgumentException("unsupported indicator line: " + raw);
    }

    private static String normalizeType(String raw) {
        String type = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if ("RSI".equals(type) || "SMA".equals(type) || "EMA".equals(type) || "MACD".equals(type) || "BOLL".equals(type)
                || "ATR".equals(type) || "PRICE".equals(type) || "DONCHIAN".equals(type) || "KDJ".equals(type)
                || "ROC".equals(type) || "CCI".equals(type) || "OBV".equals(type) || "ADX".equals(type)) {
            return type;
        }
        throw new IllegalArgumentException("unsupported indicator type: " + raw);
    }

    private static RuleSpec rule(String left) {
        RuleSpec spec = new RuleSpec();
        spec.setType("gt");
        spec.setLeft(left);
        spec.setRight(0);
        return spec;
    }

    private static Map<Long, Candle> dummyKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = 1_704_067_200_000L;
        for (int i = 0; i < 120; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = dummyClose(i);
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000 + i)));
        }
        return klines;
    }

    static BigDecimal dummyClose(int i) {
        BigDecimal wave = DecimalUtils.of(String.valueOf(Math.sin(i / 3.0)));
        return DecimalUtils.add(DecimalUtils.of(100), DecimalUtils.add(DecimalUtils.multiply(wave, DecimalUtils.of(8)),
                DecimalUtils.multiply(DecimalUtils.of(i), DecimalUtils.of("0.2"))));
    }
}
