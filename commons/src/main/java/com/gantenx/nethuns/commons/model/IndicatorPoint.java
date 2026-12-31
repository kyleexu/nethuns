package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;

public class IndicatorPoint {

    private long t;
    private BigDecimal v;

    public long getT() {
        return t;
    }

    public void setT(long t) {
        this.t = t;
    }

    public BigDecimal getV() {
        return v;
    }

    public void setV(BigDecimal v) {
        this.v = v;
    }
}
