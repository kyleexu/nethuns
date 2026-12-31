package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class EmaIndicator extends AbstractIndicator<BigDecimal> {

    private final Indicator<BigDecimal> source;
    private final int period;

    public EmaIndicator(Map<Long, Candle> klineMap, int period) {
        this(new PriceIndicator(klineMap, PriceSource.CLOSE), period);
    }

    public EmaIndicator(Indicator<BigDecimal> source, int period) {
        super(source.getKlineMap());
        this.source = source;
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
    }

    public int getPeriod() {
        return period;
    }

    public Indicator<BigDecimal> getSource() {
        return source;
    }

    @Override
    public void refresh() {
        source.refresh();
        super.refresh();
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        return EmaCalculator.calculate(IndicatorSupport.valuesOf(source), period);
    }
}
