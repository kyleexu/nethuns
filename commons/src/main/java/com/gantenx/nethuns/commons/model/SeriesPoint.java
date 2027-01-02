package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SeriesPoint {

    private long t;
    private String date;
    private BigDecimal v;

}
