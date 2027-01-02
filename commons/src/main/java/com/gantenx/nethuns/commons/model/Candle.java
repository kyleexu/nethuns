package com.gantenx.nethuns.commons.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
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

}
