package com.gantenx.nethuns.indicator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.backtest.BacktestRequest;
import com.gantenx.nethuns.backtest.IndicatorSpec;
import com.gantenx.nethuns.backtest.RuleSpec;
import com.gantenx.nethuns.backtest.StrategyCompiler;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.config.ExecutorConfig;

@Service
public class IndicatorService {

    private final IndicatorRepository indicators;

    public IndicatorService(IndicatorRepository indicators) {
        this.indicators = indicators;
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
        return indicator;
    }

    public SavedIndicator update(String id, IndicatorWriteRequest request) {
        SavedIndicator existing = get(id);
        SavedIndicator indicator = fromRequest(request, id);
        indicator.setId(existing.getId());
        indicator.setCreatedAt(existing.getCreatedAt());
        indicator.setUpdatedAt(System.currentTimeMillis());
        validate(indicator);
        indicators.update(indicator);
        return indicator;
    }

    public void delete(String id) {
        get(id);
        for (SavedIndicator item : indicators.list()) {
            if (item.getInputs() == null) {
                continue;
            }
            for (IndicatorInput input : item.getInputs()) {
                if (input != null && id.equals(input.getIndicatorId())) {
                    throw new IllegalArgumentException("indicator is used by " + item.getName());
                }
            }
        }
        indicators.delete(id);
    }

    public List<IndicatorSpec> snapshot(String id) {
        List<IndicatorSpec> specs = new ArrayList<IndicatorSpec>();
        expand(get(id), specs, new LinkedHashSet<String>());
        return specs;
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

    private void validate(SavedIndicator indicator) {
        List<IndicatorSpec> specs = new ArrayList<IndicatorSpec>();
        expand(indicator, specs, new LinkedHashSet<String>());
        IndicatorSpec output = specs.get(specs.size() - 1);
        BacktestRequest request = new BacktestRequest();
        request.setStrategy("RULES");
        request.setIndicators(specs);
        request.setEntry(rule(output.getId()));
        request.setExit(rule(output.getId()));
        StrategyCompiler.compile(request, dummyKlines(), ExecutorConfig.defaultConfig());
    }

    private void expand(SavedIndicator indicator, List<IndicatorSpec> specs, Set<String> stack) {
        if (!stack.add(indicator.getId() == null ? indicator.getName() : indicator.getId())) {
            throw new IllegalArgumentException("indicator reference cycle");
        }
        String outputId = snapshotId(indicator);
        if ("RAW".equals(indicator.getKind())) {
            if (!contains(specs, outputId)) {
                specs.add(rawSpec(indicator, outputId));
            }
            stack.remove(indicator.getId() == null ? indicator.getName() : indicator.getId());
            return;
        }
        Map<String, String> aliases = new LinkedHashMap<String, String>();
        for (IndicatorInput input : indicator.getInputs()) {
            SavedIndicator source = get(input.getIndicatorId());
            expand(source, specs, stack);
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
        stack.remove(indicator.getId() == null ? indicator.getName() : indicator.getId());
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

    private static String normalizeType(String raw) {
        String type = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if ("RSI".equals(type) || "SMA".equals(type) || "EMA".equals(type) || "MACD".equals(type) || "BOLL".equals(type)
                || "ATR".equals(type) || "PRICE".equals(type)) {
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
            double close = 100.0 + Math.sin(i / 3.0) * 8 + i * 0.2;
            klines.put(timestamp, new Candle(timestamp, close, close + 1, close - 1, close, 1000 + i));
        }
        return klines;
    }
}
