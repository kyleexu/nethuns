package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class ChartCandle {

    private long t;
    private String date;
    private BigDecimal open;
    private BigDecimal high;
    private BigDecimal low;
    private BigDecimal close;
    private BigDecimal volume;

}
