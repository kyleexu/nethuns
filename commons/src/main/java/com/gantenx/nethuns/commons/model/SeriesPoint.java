package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class SeriesPoint {

    private long t;
    private String date;
    private BigDecimal v;

}
