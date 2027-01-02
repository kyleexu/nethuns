package com.gantenx.nethuns.controller.model;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class QuoteView {

    private String symbol;
    private String source;
    private BigDecimal last;
    private BigDecimal open;
    private BigDecimal high;
    private BigDecimal low;
    private BigDecimal prevClose;
    private BigDecimal change;
    private BigDecimal changePct;
    private long ts;
    private boolean stale;

}
