package com.gantenx.nethuns.indicator;

import java.util.List;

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
    private Double multiplier;
    private String line;
    private String formula;
    private List<IndicatorInput> inputs;
    private boolean builtin;
    private long createdAt;
    private long updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Integer getPeriod() {
        return period;
    }

    public void setPeriod(Integer period) {
        this.period = period;
    }

    public Integer getFast() {
        return fast;
    }

    public void setFast(Integer fast) {
        this.fast = fast;
    }

    public Integer getSlow() {
        return slow;
    }

    public void setSlow(Integer slow) {
        this.slow = slow;
    }

    public Integer getSignal() {
        return signal;
    }

    public void setSignal(Integer signal) {
        this.signal = signal;
    }

    public Double getMultiplier() {
        return multiplier;
    }

    public void setMultiplier(Double multiplier) {
        this.multiplier = multiplier;
    }

    public String getLine() {
        return line;
    }

    public void setLine(String line) {
        this.line = line;
    }

    public String getFormula() {
        return formula;
    }

    public void setFormula(String formula) {
        this.formula = formula;
    }

    public List<IndicatorInput> getInputs() {
        return inputs;
    }

    public void setInputs(List<IndicatorInput> inputs) {
        this.inputs = inputs;
    }

    public boolean isBuiltin() {
        return builtin;
    }

    public void setBuiltin(boolean builtin) {
        this.builtin = builtin;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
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
