package com.gantenx.nethuns.model.indicator;

import java.math.BigDecimal;

import java.util.List;

import lombok.Data;

@Data
public class IndicatorWriteRequest {

    private String name;
    private String kind;
    private String type;
    private String source;
    private Integer period;
    private Integer fast;
    private Integer slow;
    private Integer signal;
    private BigDecimal multiplier;
    private String line;
    private String formula;
    private List<IndicatorInput> inputs;

}
