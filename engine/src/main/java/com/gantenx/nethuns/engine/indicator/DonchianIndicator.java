package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class DonchianIndicator extends AbstractIndicator<DonchianDetail> {

    private final int period;
    private final Indicator<BigDecimal> high;
    private final Indicator<BigDecimal> low;

    public DonchianIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 20);
    }

    public DonchianIndicator(Map<Long, Candle> klineMap, int period) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
        this.high = new LineView(klineMap, this, timestamp -> valueOf(timestamp, true));
        this.low = new LineView(klineMap, this, timestamp -> valueOf(timestamp, false));
    }

    public int getPeriod() {
        return period;
    }

    public Indicator<BigDecimal> getHigh() {
        return high;
    }

    public Indicator<BigDecimal> getLow() {
        return low;
    }

    @Override
    public void refresh() {
        super.refresh();
        high.refresh();
        low.refresh();
    }

    @Override
    protected Map<Long, DonchianDetail> calculate() {
        return DonchianCalculator.calculate(getKlineMap(), period);
    }

    private BigDecimal valueOf(Long timestamp, boolean highLine) {
        DonchianDetail detail = getResultMap() == null ? null : getResultMap().get(timestamp);
        if (detail == null) {
            return null;
        }
        return highLine ? detail.getHigh() : detail.getLow();
    }
}
