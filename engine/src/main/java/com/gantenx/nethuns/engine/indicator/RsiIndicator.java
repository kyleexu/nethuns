package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.constant.Constants;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

public class RsiIndicator extends AbstractIndicator<BigDecimal> {

    private final int period;

    public RsiIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, Constants.RSI_PERIOD);
    }

    public RsiIndicator(Map<Long, Candle> klineMap, int period) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
    }

    public int getPeriod() {
        return period;
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        return RsiCalculator.calculateRSI(super.getKlineMap(), period);
    }
}
