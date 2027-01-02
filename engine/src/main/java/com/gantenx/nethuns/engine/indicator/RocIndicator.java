package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

public class RocIndicator extends AbstractIndicator<BigDecimal> {

    private final int period;

    public RocIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 12);
    }

    public RocIndicator(Map<Long, Candle> klineMap, int period) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
    }

    public int getPeriod() {
        return period;
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        return RocCalculator.calculate(super.getKlineMap(), period);
    }
}
