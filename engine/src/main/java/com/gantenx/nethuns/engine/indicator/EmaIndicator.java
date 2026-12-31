package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class EmaIndicator extends AbstractIndicator<Double> {

    private final Indicator<Double> source;
    private final int period;

    public EmaIndicator(Map<Long, Candle> klineMap, int period) {
        this(new PriceIndicator(klineMap, PriceSource.CLOSE), period);
    }

    public EmaIndicator(Indicator<Double> source, int period) {
        super(source.getKlineMap());
        this.source = source;
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
    }

    public int getPeriod() {
        return period;
    }

    public Indicator<Double> getSource() {
        return source;
    }

    @Override
    public void refresh() {
        source.refresh();
        super.refresh();
    }

    @Override
    protected Map<Long, Double> calculate() {
        return EmaCalculator.calculate(IndicatorSupport.valuesOf(source), period);
    }
}
