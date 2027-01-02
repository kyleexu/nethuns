package com.gantenx.nethuns.strategy.service;

import com.gantenx.nethuns.strategy.model.SavedStrategy;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.StrategyWriteRequest;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.model.converter.StrategyConverter;
import com.gantenx.nethuns.persistence.StrategyRepository;
import com.gantenx.nethuns.commons.StrategyNotFoundException;

@Service
public class StrategyService {

    private final StrategyRepository strategies;

    public StrategyService(StrategyRepository strategies) {
        this.strategies = strategies;
    }

    public List<SavedStrategy> list() {
        return StrategyConverter.toStrategies(strategies.list());
    }

    public SavedStrategy get(String id) {
        SavedStrategy strategy = StrategyConverter.toStrategy(strategies.find(id));
        if (strategy == null) {
            throw new StrategyNotFoundException("strategy not found");
        }
        return strategy;
    }

    public SavedStrategy create(StrategyWriteRequest request) {
        SavedStrategy strategy = fromRequest(request);
        long now = System.currentTimeMillis();
        strategy.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        strategy.setCreatedAt(now);
        strategy.setUpdatedAt(now);
        strategies.insert(StrategyConverter.toRow(strategy));
        return strategy;
    }

    public SavedStrategy update(String id, StrategyWriteRequest request) {
        SavedStrategy existing = get(id);
        SavedStrategy strategy = fromRequest(request);
        strategy.setId(existing.getId());
        strategy.setCreatedAt(existing.getCreatedAt());
        strategy.setUpdatedAt(System.currentTimeMillis());
        strategies.update(StrategyConverter.toRow(strategy));
        return strategy;
    }

    public void delete(String id) {
        get(id);
        strategies.delete(id);
    }

    public void applyTo(StrategyRun strategy) {
        if (strategy == null || strategy.getStrategyId() == null || strategy.getStrategyId().trim().isEmpty()) {
            return;
        }
        SavedStrategy saved = get(strategy.getStrategyId().trim());
        strategy.setStrategyId(saved.getId());
        strategy.setStrategyName(saved.getName());
        strategy.setStrategy(saved.getName());
        strategy.setIndicators(saved.getIndicators());
        strategy.setEntry(saved.getEntry());
        strategy.setExit(saved.getExit());
        strategy.setStopLossPct(saved.getStopLossPct());
        strategy.setTakeProfitPct(saved.getTakeProfitPct());
        strategy.setBuyPct(saved.getBuyPct());
        strategy.setAddPct(saved.getAddPct() == null ? saved.getBuyPct() : saved.getAddPct());
        strategy.setSellPct(saved.getSellPct());
        strategy.setMaxPositionPct(saved.getMaxPositionPct());
        strategy.setTrailStopPct(saved.getTrailStopPct());
    }

    private static SavedStrategy fromRequest(StrategyWriteRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("strategy is required");
        }
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("strategy name is required");
        }
        if (name.length() > 80) {
            throw new IllegalArgumentException("strategy name must be at most 80 characters");
        }
        if (request.getIndicators() == null || request.getIndicators().isEmpty()) {
            throw new IllegalArgumentException("at least one indicator is required");
        }
        if (request.getEntry() == null || request.getExit() == null) {
            throw new IllegalArgumentException("entry and exit rules are required");
        }
        SavedStrategy strategy = new SavedStrategy();
        strategy.setName(name);
        strategy.setIndicators(request.getIndicators());
        strategy.setEntry(request.getEntry());
        strategy.setExit(request.getExit());
        strategy.setStopLossPct(StrategyPercents.positiveOrNull(request.getStopLossPct()));
        strategy.setTakeProfitPct(StrategyPercents.positiveOrNull(request.getTakeProfitPct()));
        strategy.setBuyPct(StrategyPercents.sizeOrDefault(request.getBuyPct(), "buyPct"));
        BigDecimal addPct = request.getAddPct() == null ? strategy.getBuyPct() : request.getAddPct();
        strategy.setAddPct(StrategyPercents.sizeOrDefault(addPct, "addPct"));
        strategy.setSellPct(StrategyPercents.sizeOrDefault(request.getSellPct(), "sellPct"));
        strategy.setMaxPositionPct(StrategyPercents.sizeOrDefault(request.getMaxPositionPct(), "maxPositionPct"));
        strategy.setTrailStopPct(StrategyPercents.positiveOrNull(request.getTrailStopPct()));
        validate(strategy);
        return strategy;
    }

    private static void validate(SavedStrategy strategy) {
        ExecutorConfig config = ExecutorConfig.defaultConfig();
        if (strategy.getStopLossPct() != null) {
            config.setStopLossPercentage(strategy.getStopLossPct());
        }
        if (strategy.getTakeProfitPct() != null) {
            config.setTakeProfitPercentage(strategy.getTakeProfitPct());
        }
        if (strategy.getTrailStopPct() != null) {
            config.setTrailStopPercentage(strategy.getTrailStopPct());
        }
        config.setDefaultBuyProportion(StrategyPercents.proportion(strategy.getBuyPct()));
        config.setDefaultAddProportion(StrategyPercents.proportion(
                strategy.getAddPct() == null ? strategy.getBuyPct() : strategy.getAddPct()));
        config.setDefaultSellProportion(StrategyPercents.proportion(strategy.getSellPct()));
        config.setMaxPositionPercentage(StrategyPercents.sizeOrDefault(strategy.getMaxPositionPct(), "maxPositionPct"));
        StrategyCompiler.compile(strategyOf(strategy), dummyKlines(), config);
    }

    private static StrategyRun strategyOf(SavedStrategy saved) {
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategy("RULES");
        strategy.setIndicators(saved.getIndicators());
        strategy.setEntry(saved.getEntry());
        strategy.setExit(saved.getExit());
        return strategy;
    }

    private static Map<Long, Candle> dummyKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = 1_704_067_200_000L;
        for (int i = 0; i < 120; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(100 + i);
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000)));
        }
        return klines;
    }
}
