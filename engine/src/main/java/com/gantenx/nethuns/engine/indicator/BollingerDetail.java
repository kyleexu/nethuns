package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;

public class BollingerDetail {
    private BigDecimal middle;
    private BigDecimal upper;
    private BigDecimal lower;

    public BigDecimal getMiddle() {
        return middle;
    }

    public void setMiddle(BigDecimal middle) {
        this.middle = middle;
    }

    public BigDecimal getUpper() {
        return upper;
    }

    public void setUpper(BigDecimal upper) {
        this.upper = upper;
    }

    public BigDecimal getLower() {
        return lower;
    }

    public void setLower(BigDecimal lower) {
        this.lower = lower;
    }
}
