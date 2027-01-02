package com.gantenx.nethuns.model.indicator;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class IndicatorUsage {

    private List<NamedItem> strategies = new ArrayList<NamedItem>();
    private List<NamedItem> indicators = new ArrayList<NamedItem>();

    public void setStrategies(List<NamedItem> strategies) {
        this.strategies = strategies == null ? new ArrayList<NamedItem>() : strategies;
    }

    public void setIndicators(List<NamedItem> indicators) {
        this.indicators = indicators == null ? new ArrayList<NamedItem>() : indicators;
    }
}
