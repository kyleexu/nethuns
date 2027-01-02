package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReportOrder {

    private long t;
    private String date;
    private String side;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal fee;

}
