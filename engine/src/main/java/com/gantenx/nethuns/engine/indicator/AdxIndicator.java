package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class AdxIndicator extends AbstractIndicator<AdxDetail> {

    private final int period;
    private final Indicator<BigDecimal> adx;
    private final Indicator<BigDecimal> plusDi;
    private final Indicator<BigDecimal> minusDi;

    public AdxIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 14);
    }

    public AdxIndicator(Map<Long, Candle> klineMap, int period) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        super.resultMap = this.calculate();
        this.adx = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "adx"));
        this.plusDi = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "plus"));
        this.minusDi = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "minus"));
    }

    public int getPeriod() {
        return period;
    }

    public Indicator<BigDecimal> getAdx() {
        return adx;
    }

    public Indicator<BigDecimal> getPlusDi() {
        return plusDi;
    }

    public Indicator<BigDecimal> getMinusDi() {
        return minusDi;
    }

    @Override
    public void refresh() {
        super.refresh();
        adx.refresh();
        plusDi.refresh();
        minusDi.refresh();
    }

    @Override
    protected Map<Long, AdxDetail> calculate() {
        return AdxCalculator.calculate(getKlineMap(), period);
    }

    private BigDecimal valueOf(Long timestamp, String line) {
        AdxDetail detail = getResultMap() == null ? null : getResultMap().get(timestamp);
        if (detail == null) {
            return null;
        }
        if ("plus".equals(line)) {
            return detail.getPlusDi();
        }
        if ("minus".equals(line)) {
            return detail.getMinusDi();
        }
        return detail.getAdx();
    }
}
