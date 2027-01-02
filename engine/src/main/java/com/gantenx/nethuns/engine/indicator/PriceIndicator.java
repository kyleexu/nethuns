package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;

import lombok.Getter;
import com.gantenx.nethuns.commons.enums.PriceSource;

@Getter
public class PriceIndicator extends AbstractIndicator<BigDecimal> {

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

    @Override
    protected Map<Long, BigDecimal> calculate() {
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        Map<Long, Candle> klineMap = getKlineMap();
        for (Long timestamp : CollectionUtils.getTimestamps(klineMap)) {
            Candle candle = klineMap.get(timestamp);
            if (candle != null) {
                result.put(timestamp, valueOf(candle));
            }
        }
        return result;
    }

    private BigDecimal valueOf(Candle candle) {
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
