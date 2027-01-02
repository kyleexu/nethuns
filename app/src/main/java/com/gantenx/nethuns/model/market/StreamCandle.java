package com.gantenx.nethuns.model.market;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class StreamCandle {

    private String symbol;
    private String period;
    private long t;
    private String date;
    private BigDecimal open;
    private BigDecimal high;
    private BigDecimal low;
    private BigDecimal close;
    private BigDecimal volume;

}
