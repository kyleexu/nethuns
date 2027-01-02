package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class AdxDetail {
    private BigDecimal adx;
    private BigDecimal plusDi;
    private BigDecimal minusDi;

}
