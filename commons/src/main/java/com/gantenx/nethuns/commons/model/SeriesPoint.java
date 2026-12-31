package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;

public class SeriesPoint {

    private long t;
    private String date;
    private BigDecimal v;

    public long getT() {
        return t;
    }

    public void setT(long t) {
        this.t = t;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public BigDecimal getV() {
        return v;
    }

    public void setV(BigDecimal v) {
        this.v = v;
    }
}
