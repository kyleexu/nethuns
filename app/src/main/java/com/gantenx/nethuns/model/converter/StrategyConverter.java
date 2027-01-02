package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.persistence.StrategyRow;
import com.gantenx.nethuns.strategy.model.SavedStrategy;
import com.gantenx.nethuns.strategy.model.StrategySpec;
import com.google.gson.Gson;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class StrategyConverter {

    private static final Gson GSON = new Gson();

    public static List<SavedStrategy> toStrategies(List<StrategyRow> rows) {
        List<SavedStrategy> strategies = new ArrayList<SavedStrategy>();
        for (StrategyRow row : rows) {
            strategies.add(toStrategy(row));
        }
        return strategies;
    }

    public static StrategyRow toRow(SavedStrategy strategy) {
        StrategyRow row = new StrategyRow();
        row.setId(strategy.getId());
        row.setName(strategy.getName());
        row.setSpecJson(GSON.toJson(strategy.toSpec()));
        row.setBuyPct(strategy.getBuyPct());
        row.setAddPct(strategy.getAddPct());
        row.setSellPct(strategy.getSellPct());
        row.setMaxPositionPct(strategy.getMaxPositionPct());
        row.setStopLossPct(strategy.getStopLossPct());
        row.setTakeProfitPct(strategy.getTakeProfitPct());
        row.setTrailStopPct(strategy.getTrailStopPct());
        row.setCreatedAt(strategy.getCreatedAt());
        row.setUpdatedAt(strategy.getUpdatedAt());
        return row;
    }

    public static SavedStrategy toStrategy(StrategyRow row) {
        if (row == null) {
            return null;
        }
        SavedStrategy strategy = new SavedStrategy();
        strategy.setId(row.getId());
        strategy.setName(row.getName());
        StrategySpec spec = GSON.fromJson(row.getSpecJson(), StrategySpec.class);
        if (spec != null) {
            strategy.setIndicators(spec.getIndicators());
            strategy.setEntry(spec.getEntry());
            strategy.setExit(spec.getExit());
        }
        BigDecimal buyPct = row.getBuyPct();
        strategy.setBuyPct(buyPct == null ? DecimalUtils.HUNDRED : buyPct);
        BigDecimal addPct = row.getAddPct();
        strategy.setAddPct(addPct == null ? strategy.getBuyPct() : addPct);
        BigDecimal sellPct = row.getSellPct();
        strategy.setSellPct(sellPct == null ? DecimalUtils.HUNDRED : sellPct);
        BigDecimal maxPositionPct = row.getMaxPositionPct();
        strategy.setMaxPositionPct(maxPositionPct == null ? DecimalUtils.HUNDRED : maxPositionPct);
        strategy.setStopLossPct(row.getStopLossPct());
        strategy.setTakeProfitPct(row.getTakeProfitPct());
        strategy.setTrailStopPct(row.getTrailStopPct());
        strategy.setCreatedAt(row.getCreatedAt());
        strategy.setUpdatedAt(row.getUpdatedAt());
        return strategy;
    }
}
