package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IndicatorSpec {

    private String id;
    private String type;
    private String source;
    private Integer period;
    private Integer fast;
    private Integer slow;
    private Integer signal;
    private BigDecimal multiplier;
    private String line;
    private String formula;
    private String name;
    private String libraryId;

}
