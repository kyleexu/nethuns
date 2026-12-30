package com.gantenx.nethuns;

public class QuoteSnapshot {

    private final String symbol;
    private final String source;
    private final double last;
    private final Double open;
    private final Double high;
    private final Double low;
    private final Double prevClose;
    private final long ts;
    private final boolean stale;

    public QuoteSnapshot(String symbol, String source, double last, Double open, Double high, Double low,
            Double prevClose, long ts, boolean stale) {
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

    public String getSymbol() {
        return symbol;
    }

    public String getSource() {
        return source;
    }

    public double getLast() {
        return last;
    }

    public Double getOpen() {
        return open;
    }

    public Double getHigh() {
        return high;
    }

    public Double getLow() {
        return low;
    }

    public Double getPrevClose() {
        return prevClose;
    }

    public long getTs() {
        return ts;
    }

    public boolean isStale() {
        return stale;
    }

    public QuoteSnapshot withStale(boolean stale) {
        return new QuoteSnapshot(symbol, source, last, open, high, low, prevClose, ts, stale);
    }
}
