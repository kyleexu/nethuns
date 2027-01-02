package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

final class LineView extends AbstractIndicator<BigDecimal> {

    interface Picker {
        BigDecimal pick(Long timestamp);
    }

    private final Indicator<?> parent;
    private final Picker picker;

    LineView(Map<Long, Candle> klineMap, Indicator<?> parent, Picker picker) {
        super(klineMap);
        this.parent = parent;
        this.picker = picker;
        super.resultMap = this.calculate();
    }

    @Override
    public void refresh() {
        super.refresh();
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        Map<Long, BigDecimal> result = new TreeMap<Long, BigDecimal>();
        if (parent.getKlineMap() == null) {
            return result;
        }
        for (Long timestamp : parent.getKlineMap().keySet()) {
            BigDecimal value = picker.pick(timestamp);
            if (value != null) {
                result.put(timestamp, value);
            }
        }
        return result;
    }
}
