package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.indicator.RsiCalculator;

public class RsiIndicator extends AbstractIndicator<Double> {

    public RsiIndicator(Map<Long, Candle> klineMap) {
        super(klineMap);
        super.resultMap = this.calculate();
    }

    @Override
    protected Map<Long, Double> calculate() {
        return RsiCalculator.calculateRSI(super.getKlineMap());
    }
}
