package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class MacdIndicator extends AbstractIndicator<MacdDetail> {

    public enum Line {
        MACD,
        SIGNAL,
        HISTOGRAM
    }

    private final int fastPeriod;
    private final int slowPeriod;
    private final int signalPeriod;
    private final Indicator<Double> macdLine;
    private final Indicator<Double> signalLine;
    private final Indicator<Double> histogram;

    public MacdIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, 12, 26, 9);
    }

    public MacdIndicator(Map<Long, Candle> klineMap, int fastPeriod, int slowPeriod, int signalPeriod) {
        super(klineMap);
        this.fastPeriod = IndicatorSupport.requirePeriod(fastPeriod);
        this.slowPeriod = IndicatorSupport.requirePeriod(slowPeriod);
        this.signalPeriod = IndicatorSupport.requirePeriod(signalPeriod);
        super.resultMap = this.calculate();
        this.macdLine = new LineIndicator(klineMap, this, Line.MACD);
        this.signalLine = new LineIndicator(klineMap, this, Line.SIGNAL);
        this.histogram = new LineIndicator(klineMap, this, Line.HISTOGRAM);
    }

    public int getFastPeriod() {
        return fastPeriod;
    }

    public int getSlowPeriod() {
        return slowPeriod;
    }

    public int getSignalPeriod() {
        return signalPeriod;
    }

    public Indicator<Double> getMacdLine() {
        return macdLine;
    }

    public Indicator<Double> getSignalLine() {
        return signalLine;
    }

    public Indicator<Double> getHistogram() {
        return histogram;
    }

    @Override
    public void refresh() {
        super.refresh();
        macdLine.refresh();
        signalLine.refresh();
        histogram.refresh();
    }

    @Override
    protected Map<Long, MacdDetail> calculate() {
        return MacdCalculator.calculateMACDWithDetails(getKlineMap(), fastPeriod, slowPeriod, signalPeriod);
    }

    private static class LineIndicator extends AbstractIndicator<Double> {
        private final MacdIndicator parent;
        private final Line line;

        LineIndicator(Map<Long, Candle> klineMap, MacdIndicator parent, Line line) {
            super(klineMap);
            this.parent = parent;
            this.line = line;
            super.resultMap = this.calculate();
        }

        @Override
        public void refresh() {
            super.refresh();
        }

        @Override
        protected Map<Long, Double> calculate() {
            Map<Long, Double> result = new TreeMap<Long, Double>();
            Map<Long, MacdDetail> details = parent.getResultMap();
            if (details == null) {
                return result;
            }
            for (Map.Entry<Long, MacdDetail> entry : details.entrySet()) {
                MacdDetail detail = entry.getValue();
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

        private Double valueOf(MacdDetail detail) {
            switch (line) {
                case SIGNAL:
                    return detail.getSignalLine();
                case HISTOGRAM:
                    return detail.getHistogram();
                case MACD:
                default:
                    return detail.getMacdLine();
            }
        }
    }
}
