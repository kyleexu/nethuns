package com.gantenx.nethuns.engine.indicator;

import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

public class PriceIndicator extends AbstractIndicator<Double> {

    private final PriceSource source;

    public PriceIndicator(Map<Long, Candle> klineMap) {
        this(klineMap, PriceSource.CLOSE);
    }

    public PriceIndicator(Map<Long, Candle> klineMap, PriceSource source) {
        super(klineMap);
        if (source == null) {
            throw new IllegalArgumentException("price source is required");
        }
        this.source = source;
        super.resultMap = this.calculate();
    }

    public PriceSource getSource() {
        return source;
    }

    @Override
    protected Map<Long, Double> calculate() {
        Map<Long, Double> result = new TreeMap<Long, Double>();
        Map<Long, Candle> klineMap = getKlineMap();
        for (Long timestamp : CollectionUtils.getTimestamps(klineMap)) {
            Candle candle = klineMap.get(timestamp);
            if (candle != null) {
                result.put(timestamp, valueOf(candle));
            }
        }
        return result;
    }

    private double valueOf(Candle candle) {
        switch (source) {
            case OPEN:
                return candle.getOpen();
            case HIGH:
                return candle.getHigh();
            case LOW:
                return candle.getLow();
            case VOLUME:
                return candle.getVolume();
            case CLOSE:
            default:
                return candle.getClose();
        }
    }
}
