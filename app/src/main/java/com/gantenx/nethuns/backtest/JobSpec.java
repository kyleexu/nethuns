package com.gantenx.nethuns.backtest;

import java.util.List;

/** Strategy expression snapshot stored on a job. Numeric risk and size live in columns. */
public class JobSpec {

    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;

    public List<IndicatorSpec> getIndicators() {
        return indicators;
    }

    public void setIndicators(List<IndicatorSpec> indicators) {
        this.indicators = indicators;
    }

    public RuleSpec getEntry() {
        return entry;
    }

    public void setEntry(RuleSpec entry) {
        this.entry = entry;
    }

    public RuleSpec getExit() {
        return exit;
    }

    public void setExit(RuleSpec exit) {
        this.exit = exit;
    }

    public static JobSpec from(BacktestRequest request) {
        JobSpec spec = new JobSpec();
        if (request == null) {
            return spec;
        }
        spec.setIndicators(request.getIndicators());
        spec.setEntry(request.getEntry());
        spec.setExit(request.getExit());
        return spec;
    }

    public void applyTo(BacktestRequest request) {
        if (request == null) {
            return;
        }
        request.setIndicators(indicators);
        request.setEntry(entry);
        request.setExit(exit);
    }
}
