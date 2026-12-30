package com.gantenx.nethuns.engine.indicator.base;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class AbstractIndicator<T> implements Indicator<T> {

    private final Map<Long, Candle> klineMap;
    private final List<Long> timestamps = new ArrayList<>();
    protected Map<Long, T> resultMap;

    protected AbstractIndicator(Map<Long, Candle> klineMap) {
        this.klineMap = klineMap;
        refreshTimestamps();
    }

    @Override
    public void refresh() {
        refreshTimestamps();
        this.resultMap = calculate();
    }

    private void refreshTimestamps() {
        timestamps.clear();
        timestamps.addAll(klineMap.keySet());
        timestamps.sort(Long::compareTo);
    }

    @Override
    public Map<Long, Candle> getKlineMap() {
        return klineMap;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }

    protected List<Long> getTimestamps() {
        return timestamps;
    }

    protected abstract Map<Long, T> calculate();

    @Override
    public synchronized T getValue(long timestamp) {
        return resultMap.get(timestamp);
    }

    public Map<Long, T> getResultMap() {
        return resultMap;
    }
}
