package com.gantenx.nethuns.indicator;

import java.util.ArrayList;
import java.util.List;

public class IndicatorUsage {

    private List<NamedItem> strategies = new ArrayList<NamedItem>();
    private List<NamedItem> indicators = new ArrayList<NamedItem>();

    public List<NamedItem> getStrategies() {
        return strategies;
    }

    public void setStrategies(List<NamedItem> strategies) {
        this.strategies = strategies == null ? new ArrayList<NamedItem>() : strategies;
    }

    public List<NamedItem> getIndicators() {
        return indicators;
    }

    public void setIndicators(List<NamedItem> indicators) {
        this.indicators = indicators == null ? new ArrayList<NamedItem>() : indicators;
    }
}
