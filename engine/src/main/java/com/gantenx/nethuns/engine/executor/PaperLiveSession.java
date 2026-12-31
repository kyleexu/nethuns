package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import lombok.extern.slf4j.Slf4j;

/**
 * 持续仿真盘会话：先用已收盘 K 线预热指标，不产生成交，再只推进更新的已收盘 bar。
 */
@Slf4j
public class PaperLiveSession {

    private final PaperRuntime runtime;
    private final Map<Long, Candle> klines;
    private final Runnable refreshIndicators;
    private long lastTimestamp = Long.MIN_VALUE;
    private boolean started;

    public PaperLiveSession(PaperRuntime runtime, Map<Long, Candle> klines, Runnable refreshIndicators) {
        this.runtime = runtime;
        this.klines = klines;
        this.refreshIndicators = refreshIndicators == null ? () -> {
        } : refreshIndicators;
    }

    public void warmup() {
        if (started) {
            throw new IllegalStateException("Paper live session already started");
        }
        List<Long> timestamps = new ArrayList<>(klines.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            runtime.warmBar(klines.get(timestamp));
            lastTimestamp = timestamp;
        }
        started = true;
        log.info("PAPER live warmup completed: bars={} lastTimestamp={}", timestamps.size(), lastTimestamp);
    }

    public int ingest(Map<Long, Candle> completedBars) {
        if (!started) {
            throw new IllegalStateException("Paper live session has not been warmed up");
        }
        if (completedBars == null || completedBars.isEmpty()) {
            return 0;
        }
        List<Long> timestamps = new ArrayList<>(completedBars.keySet());
        timestamps.sort(Long::compareTo);
        int added = 0;
        for (Long timestamp : timestamps) {
            if (timestamp <= lastTimestamp) {
                continue;
            }
            Candle candle = completedBars.get(timestamp);
            klines.put(timestamp, candle);
            refreshIndicators.run();
            runtime.onBar(candle);
            lastTimestamp = timestamp;
            added++;
            log.info("PAPER live advanced: timestamp={} close={} balance={}", timestamp, candle.getClose(),
                    runtime.getBroker().getBalance());
        }
        return added;
    }

    public PaperRuntime getRuntime() {
        return runtime;
    }

    public long getLastTimestamp() {
        return lastTimestamp;
    }

    public boolean isStarted() {
        return started;
    }
}
