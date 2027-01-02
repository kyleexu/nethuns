package com.gantenx.nethuns.indicator;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IndicatorCheck {

    private boolean ok;
    private List<NamedItem> raw = new ArrayList<NamedItem>();

    public void setRaw(List<NamedItem> raw) {
        this.raw = raw == null ? new ArrayList<NamedItem>() : raw;
    }
}
