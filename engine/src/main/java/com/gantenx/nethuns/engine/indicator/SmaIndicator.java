package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class SmaIndicator extends AbstractIndicator<Double> {

    private final Indicator<Double> source;
    private final int period;

    public SmaIndicator(Map<Long, Candle> klineMap, int period) {
        this(new PriceIndicator(klineMap, PriceSource.CLOSE), period);
    }

    public SmaIndicator(Indicator<Double> source, int period) {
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
        return SmaCalculator.calculate(IndicatorSupport.valuesOf(source),
                CollectionUtils.getTimestamps(getKlineMap()), period);
    }
}
