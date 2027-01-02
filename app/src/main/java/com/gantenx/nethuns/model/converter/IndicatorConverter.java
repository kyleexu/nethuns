package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.model.indicator.IndicatorWriteRequest;
import com.gantenx.nethuns.model.indicator.SavedIndicator;
import com.gantenx.nethuns.persistence.IndicatorRow;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

public class IndicatorConverter {

    private static final Gson GSON = new Gson();

    public static List<SavedIndicator> toIndicators(List<IndicatorRow> rows) {
        List<SavedIndicator> indicators = new ArrayList<SavedIndicator>();
        for (IndicatorRow row : rows) {
            indicators.add(toIndicator(row));
        }
        return indicators;
    }

    public static IndicatorRow toRow(SavedIndicator indicator) {
        IndicatorRow row = new IndicatorRow();
        row.setId(indicator.getId());
        row.setName(indicator.getName());
        row.setKind(indicator.getKind());
        row.setSpecJson(GSON.toJson(indicator.toSpec()));
        row.setBuiltin(indicator.isBuiltin() ? 1 : 0);
        row.setCreatedAt(indicator.getCreatedAt());
        row.setUpdatedAt(indicator.getUpdatedAt());
        return row;
    }

    public static SavedIndicator toIndicator(IndicatorRow row) {
        if (row == null) {
            return null;
        }
        SavedIndicator indicator = new SavedIndicator();
        indicator.setId(row.getId());
        indicator.setName(row.getName());
        indicator.setKind(row.getKind());
        IndicatorWriteRequest spec = GSON.fromJson(row.getSpecJson(), IndicatorWriteRequest.class);
        if (spec != null) {
            indicator.setType(spec.getType());
            indicator.setSource(spec.getSource());
            indicator.setPeriod(spec.getPeriod());
            indicator.setFast(spec.getFast());
            indicator.setSlow(spec.getSlow());
            indicator.setSignal(spec.getSignal());
            indicator.setMultiplier(spec.getMultiplier());
            indicator.setLine(spec.getLine());
            indicator.setFormula(spec.getFormula());
            indicator.setInputs(spec.getInputs());
        }
        indicator.setBuiltin(row.getBuiltin() != 0);
        indicator.setCreatedAt(row.getCreatedAt());
        indicator.setUpdatedAt(row.getUpdatedAt());
        return indicator;
    }
}
