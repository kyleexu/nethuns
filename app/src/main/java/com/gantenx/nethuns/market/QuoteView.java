package com.gantenx.nethuns.market;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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
