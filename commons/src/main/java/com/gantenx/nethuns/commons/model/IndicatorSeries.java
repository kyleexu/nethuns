package com.gantenx.nethuns.commons.model;

import java.util.ArrayList;
import java.util.List;

public class IndicatorSeries {

    private String name;
    private List<IndicatorPoint> values = new ArrayList<IndicatorPoint>();

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<IndicatorPoint> getValues() {
        return values;
    }

    public void setValues(List<IndicatorPoint> values) {
        this.values = values == null ? new ArrayList<IndicatorPoint>() : values;
    }
}
