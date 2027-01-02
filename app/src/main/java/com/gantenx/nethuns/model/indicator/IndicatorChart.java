package com.gantenx.nethuns.model.indicator;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.IndicatorSeries;

import lombok.Data;

@Data
public class IndicatorChart {

    private String id;
    private String name;
    private boolean overlay;
    private List<IndicatorSeries> lines = new ArrayList<IndicatorSeries>();

    public void setLines(List<IndicatorSeries> lines) {
        this.lines = lines == null ? new ArrayList<IndicatorSeries>() : lines;
    }
}
