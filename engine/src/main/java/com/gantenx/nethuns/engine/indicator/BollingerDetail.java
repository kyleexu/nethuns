package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class BollingerDetail {
    private BigDecimal middle;
    private BigDecimal upper;
    private BigDecimal lower;

}
