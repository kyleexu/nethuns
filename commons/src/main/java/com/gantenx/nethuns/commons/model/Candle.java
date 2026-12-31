package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public class Candle extends Time {
    private BigDecimal open;
    private BigDecimal high;
    private BigDecimal low;
    private BigDecimal close;
    private BigDecimal volume;

    public Candle(long timestamp) {
        super(timestamp);
    }

    public Candle(long timestamp, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, BigDecimal volume) {
        super(timestamp);
        this.open = open;
        this.high = high;
        this.low = low;
        this.close = close;
        this.volume = volume;
    }

    public Candle(long timestamp, long open, long high, long low, long close, long volume) {
        this(timestamp, DecimalUtils.of(open), DecimalUtils.of(high), DecimalUtils.of(low), DecimalUtils.of(close), DecimalUtils.of(volume));
    }

    public BigDecimal getOpen() {
        return open;
    }

    public void setOpen(BigDecimal open) {
        this.open = open;
    }

    public BigDecimal getHigh() {
        return high;
    }

    public void setHigh(BigDecimal high) {
        this.high = high;
    }

    public BigDecimal getLow() {
        return low;
    }

    public void setLow(BigDecimal low) {
        this.low = low;
    }

    public BigDecimal getClose() {
        return close;
    }

    public void setClose(BigDecimal close) {
        this.close = close;
    }

    public BigDecimal getVolume() {
        return volume;
    }

    public void setVolume(BigDecimal volume) {
        this.volume = volume;
    }
}
