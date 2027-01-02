package com.gantenx.nethuns.market;

import java.math.BigDecimal;

import lombok.Getter;

@Getter
public class QuoteSnapshot {

    private final String symbol;
    private final String source;
    private final BigDecimal last;
    private final BigDecimal open;
    private final BigDecimal high;
    private final BigDecimal low;
    private final BigDecimal prevClose;
    private final long ts;
    private final boolean stale;

    public QuoteSnapshot(String symbol, String source, BigDecimal last, BigDecimal open, BigDecimal high, BigDecimal low,
            BigDecimal prevClose, long ts, boolean stale) {
        this.symbol = symbol;
        this.source = source;
        this.last = last;
        this.open = open;
        this.high = high;
        this.low = low;
        this.prevClose = prevClose;
        this.ts = ts;
        this.stale = stale;
    }

    public QuoteSnapshot withStale(boolean stale) {
        return new QuoteSnapshot(symbol, source, last, open, high, low, prevClose, ts, stale);
    }
}
