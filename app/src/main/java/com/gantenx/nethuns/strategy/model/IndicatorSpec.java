package com.gantenx.nethuns.strategy.model;

import java.math.BigDecimal;

import lombok.Data;

@Data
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
