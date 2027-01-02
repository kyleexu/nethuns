package com.gantenx.nethuns.commons.model;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IndicatorSeries {

    private String name;
    private List<IndicatorPoint> values = new ArrayList<IndicatorPoint>();

    public void setValues(List<IndicatorPoint> values) {
        this.values = values == null ? new ArrayList<IndicatorPoint>() : values;
    }
}
