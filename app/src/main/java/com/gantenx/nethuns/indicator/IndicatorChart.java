package com.gantenx.nethuns.indicator;

import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.IndicatorSeries;

public class IndicatorChart {

    private String id;
    private String name;
    private boolean overlay;
    private List<IndicatorSeries> lines = new ArrayList<IndicatorSeries>();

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

    public boolean isOverlay() {
        return overlay;
    }

    public void setOverlay(boolean overlay) {
        this.overlay = overlay;
    }

    public List<IndicatorSeries> getLines() {
        return lines;
    }

    public void setLines(List<IndicatorSeries> lines) {
        this.lines = lines == null ? new ArrayList<IndicatorSeries>() : lines;
    }
}
