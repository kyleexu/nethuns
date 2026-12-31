package com.gantenx.nethuns.indicator;

import java.util.ArrayList;
import java.util.List;

public class IndicatorCheck {

    private boolean ok;
    private List<NamedItem> raw = new ArrayList<NamedItem>();

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public List<NamedItem> getRaw() {
        return raw;
    }

    public void setRaw(List<NamedItem> raw) {
        this.raw = raw == null ? new ArrayList<NamedItem>() : raw;
    }
}
