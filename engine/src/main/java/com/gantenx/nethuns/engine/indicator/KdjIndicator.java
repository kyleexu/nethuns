package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class KdjIndicator extends AbstractIndicator<KdjDetail> {

    private final int period;
    private final int kPeriod;
    private final int dPeriod;
    private final Indicator<BigDecimal> k;
    private final Indicator<BigDecimal> d;
    private final Indicator<BigDecimal> j;

    public KdjIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 9, 3, 3);
    }

    public KdjIndicator(Map<Long, Candle> klineMap, int period, int kPeriod, int dPeriod) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        this.kPeriod = IndicatorSupport.requirePeriod(kPeriod);
        this.dPeriod = IndicatorSupport.requirePeriod(dPeriod);
        super.resultMap = this.calculate();
        this.k = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "k"));
        this.d = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "d"));
        this.j = new LineView(klineMap, this, timestamp -> valueOf(timestamp, "j"));
    }

    public int getPeriod() {
        return period;
    }

    public int getKPeriod() {
        return kPeriod;
    }

    public int getDPeriod() {
        return dPeriod;
    }

    public Indicator<BigDecimal> getK() {
        return k;
    }

    public Indicator<BigDecimal> getD() {
        return d;
    }

    public Indicator<BigDecimal> getJ() {
        return j;
    }

    @Override
    public void refresh() {
        super.refresh();
        k.refresh();
        d.refresh();
        j.refresh();
    }

    @Override
    protected Map<Long, KdjDetail> calculate() {
        return KdjCalculator.calculate(getKlineMap(), period, kPeriod, dPeriod);
    }

    private BigDecimal valueOf(Long timestamp, String line) {
        KdjDetail detail = getResultMap() == null ? null : getResultMap().get(timestamp);
        if (detail == null) {
            return null;
        }
        if ("d".equals(line)) {
            return detail.getD();
        }
        if ("j".equals(line)) {
            return detail.getJ();
        }
        return detail.getK();
    }
}
