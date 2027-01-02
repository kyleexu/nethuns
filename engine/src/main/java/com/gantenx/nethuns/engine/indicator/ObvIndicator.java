package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

public class ObvIndicator extends AbstractIndicator<BigDecimal> {

    public ObvIndicator(Map<Long, Candle> klineMap) {
        super(klineMap);
        super.resultMap = this.calculate();
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        return ObvCalculator.calculate(super.getKlineMap());
    }
}
