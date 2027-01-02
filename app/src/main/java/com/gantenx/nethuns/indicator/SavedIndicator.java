package com.gantenx.nethuns.indicator;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SavedIndicator {

    private String id;
    private String name;
    private String kind;
    private String type;
    private String source;
    private Integer period;
    private Integer fast;
    private Integer slow;
    private Integer signal;
    private BigDecimal multiplier;
    private String line;
    private String formula;
    private List<IndicatorInput> inputs;
    private boolean builtin;
    private long createdAt;
    private long updatedAt;

    public SavedIndicator copy() {
        SavedIndicator next = new SavedIndicator();
        next.setId(id);
        next.setName(name);
        next.setKind(kind);
        next.setType(type);
        next.setSource(source);
        next.setPeriod(period);
        next.setFast(fast);
        next.setSlow(slow);
        next.setSignal(signal);
        next.setMultiplier(multiplier);
        next.setLine(line);
        next.setFormula(formula);
        next.setInputs(copyInputs(inputs));
        next.setBuiltin(builtin);
        next.setCreatedAt(createdAt);
        next.setUpdatedAt(updatedAt);
        return next;
    }

    private static List<IndicatorInput> copyInputs(List<IndicatorInput> inputs) {
        if (inputs == null) {
            return null;
        }
        List<IndicatorInput> copied = new ArrayList<IndicatorInput>();
        for (IndicatorInput input : inputs) {
            if (input == null) {
                continue;
            }
            IndicatorInput item = new IndicatorInput();
            item.setAlias(input.getAlias());
            item.setIndicatorId(input.getIndicatorId());
            copied.add(item);
        }
        return copied;
    }

    public IndicatorWriteRequest toSpec() {
        IndicatorWriteRequest spec = new IndicatorWriteRequest();
        spec.setKind(kind);
        spec.setType(type);
        spec.setSource(source);
        spec.setPeriod(period);
        spec.setFast(fast);
        spec.setSlow(slow);
        spec.setSignal(signal);
        spec.setMultiplier(multiplier);
        spec.setLine(line);
        spec.setFormula(formula);
        spec.setInputs(inputs);
        return spec;
    }
}
