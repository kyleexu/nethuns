package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class BollingerBandsIndicator extends AbstractIndicator<BollingerDetail> {

    public enum Band {
        MIDDLE,
        UPPER,
        LOWER
    }

    private final int period;
    private final double multiplier;
    private final Indicator<Double> middle;
    private final Indicator<Double> upper;
    private final Indicator<Double> lower;

    public BollingerBandsIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 20, 2.0);
    }

    public BollingerBandsIndicator(Map<Long, Candle> klineMap, int period, double multiplier) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        if (multiplier <= 0) {
            throw new IllegalArgumentException("multiplier must be > 0");
        }
        this.multiplier = multiplier;
        super.resultMap = this.calculate();
        this.middle = new BandIndicator(klineMap, this, Band.MIDDLE);
        this.upper = new BandIndicator(klineMap, this, Band.UPPER);
        this.lower = new BandIndicator(klineMap, this, Band.LOWER);
    }

    public int getPeriod() {
        return period;
    }

    public double getMultiplier() {
        return multiplier;
    }

    public Indicator<Double> getMiddle() {
        return middle;
    }

    public Indicator<Double> getUpper() {
        return upper;
    }

    public Indicator<Double> getLower() {
        return lower;
    }

    @Override
    public void refresh() {
        super.refresh();
        middle.refresh();
        upper.refresh();
        lower.refresh();
    }

    @Override
    protected Map<Long, BollingerDetail> calculate() {
        return BollingerCalculator.calculate(getKlineMap(), period, multiplier);
    }

    private static class BandIndicator extends AbstractIndicator<Double> {
        private final BollingerBandsIndicator parent;
        private final Band band;

        BandIndicator(Map<Long, Candle> klineMap, BollingerBandsIndicator parent, Band band) {
            super(klineMap);
            this.parent = parent;
            this.band = band;
            super.resultMap = this.calculate();
        }

        @Override
        protected Map<Long, Double> calculate() {
            Map<Long, Double> result = new TreeMap<Long, Double>();
            Map<Long, BollingerDetail> details = parent.getResultMap();
            if (details == null) {
                return result;
            }
            for (Map.Entry<Long, BollingerDetail> entry : details.entrySet()) {
                BollingerDetail detail = entry.getValue();
                if (detail == null) {
                    continue;
                }
                Double value = valueOf(detail);
                if (value != null) {
                    result.put(entry.getKey(), value);
                }
            }
            return result;
        }

        private Double valueOf(BollingerDetail detail) {
            switch (band) {
                case UPPER:
                    return detail.getUpper();
                case LOWER:
                    return detail.getLower();
                case MIDDLE:
                default:
                    return detail.getMiddle();
            }
        }
    }
}
