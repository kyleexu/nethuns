package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class BollingerBandsIndicator extends AbstractIndicator<BollingerDetail> {

    public enum Band {
        MIDDLE,
        UPPER,
        LOWER
    }

    private final int period;
    private final BigDecimal multiplier;
    private final Indicator<BigDecimal> middle;
    private final Indicator<BigDecimal> upper;
    private final Indicator<BigDecimal> lower;

    public BollingerBandsIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 20, DecimalUtils.TWO);
    }

    public BollingerBandsIndicator(Map<Long, Candle> klineMap, int period, BigDecimal multiplier) {
        super(klineMap);
        this.period = IndicatorSupport.requirePeriod(period);
        if (multiplier == null || DecimalUtils.le(multiplier, DecimalUtils.ZERO)) {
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

    public BigDecimal getMultiplier() {
        return multiplier;
    }

    public Indicator<BigDecimal> getMiddle() {
        return middle;
    }

    public Indicator<BigDecimal> getUpper() {
        return upper;
    }

    public Indicator<BigDecimal> getLower() {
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

    private static class BandIndicator extends AbstractIndicator<BigDecimal> {
        private final BollingerBandsIndicator parent;
        private final Band band;

        BandIndicator(Map<Long, Candle> klineMap, BollingerBandsIndicator parent, Band band) {
            super(klineMap);
            this.parent = parent;
            this.band = band;
            super.resultMap = this.calculate();
        }

        @Override
        protected Map<Long, BigDecimal> calculate() {
            Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
            Map<Long, BollingerDetail> details = parent.getResultMap();
            if (details == null) {
                return result;
            }
            for (Map.Entry<Long, BollingerDetail> entry : details.entrySet()) {
                BollingerDetail detail = entry.getValue();
                if (detail == null) {
                    continue;
                }
                BigDecimal value = valueOf(detail);
                if (value != null) {
                    result.put(entry.getKey(), value);
                }
            }
            return result;
        }

        private BigDecimal valueOf(BollingerDetail detail) {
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
