package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;

public class AdxDetail {
    private BigDecimal adx;
    private BigDecimal plusDi;
    private BigDecimal minusDi;

    public BigDecimal getAdx() {
        return adx;
    }

    public void setAdx(BigDecimal adx) {
        this.adx = adx;
    }

    public BigDecimal getPlusDi() {
        return plusDi;
    }

    public void setPlusDi(BigDecimal plusDi) {
        this.plusDi = plusDi;
    }

    public BigDecimal getMinusDi() {
        return minusDi;
    }

    public void setMinusDi(BigDecimal minusDi) {
        this.minusDi = minusDi;
    }
}
