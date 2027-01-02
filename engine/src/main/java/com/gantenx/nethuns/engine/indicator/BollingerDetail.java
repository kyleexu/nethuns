package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BollingerDetail {
    private BigDecimal middle;
    private BigDecimal upper;
    private BigDecimal lower;

}
