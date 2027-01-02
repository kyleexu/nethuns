package com.gantenx.nethuns.engine.executor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import lombok.extern.slf4j.Slf4j;

import lombok.Getter;

/**
 * 持续仿真盘会话：先用已收盘 K 线预热指标，不产生成交，再只推进更新的已收盘 bar。
 */
@Slf4j
public class PaperLiveSession {

    private final TradeEventProxy proxy;
    @Getter
    private final String jobId;
    private final Map<Long, Candle> klines;
    private final Runnable refreshIndicators;
    @Getter
    private long lastTimestamp = Long.MIN_VALUE;
    private boolean started;

    public PaperLiveSession(TradeEventProxy proxy, String jobId, Map<Long, Candle> klines, Runnable refreshIndicators) {
        if (proxy == null) {
            throw new IllegalArgumentException("Trade event proxy is required");
        }
        if (jobId == null || jobId.trim().isEmpty()) {
            throw new IllegalArgumentException("Job id is required");
        }
        this.proxy = proxy;
        this.jobId = jobId.trim();
        this.klines = klines;
        this.refreshIndicators = refreshIndicators == null ? () -> {
        } : refreshIndicators;
    }

    public TradeRuntime getRuntime() {
        return proxy.runtime(jobId);
    }

    public void warmup() {
        if (started) {
            throw new IllegalStateException("Paper live session already started");
        }
        List<Long> timestamps = new ArrayList<>(klines.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            proxy.onEvent(TradeEvent.warm(jobId, klines.get(timestamp)));
            lastTimestamp = timestamp;
        }
        started = true;
        log.info("PAPER live warmup completed: bars={} lastTimestamp={}", timestamps.size(), lastTimestamp);
    }

    public int ingest(Map<Long, Candle> completedBars) {
        if (!started) {
            throw new IllegalStateException("Paper live session has not been warmed up");
        }
        TradeRuntime runtime = getRuntime();
        if (runtime.isStopped() || completedBars == null || completedBars.isEmpty()) {
            return 0;
        }
        List<Long> timestamps = new ArrayList<>(completedBars.keySet());
        timestamps.sort(Long::compareTo);
        List<Long> newer = new ArrayList<Long>();
        for (Long timestamp : timestamps) {
            if (timestamp > lastTimestamp) {
                newer.add(timestamp);
            }
        }
        if (newer.isEmpty()) {
            return 0;
        }
        Long next = newer.get(0);
        Candle candle = completedBars.get(next);
        klines.put(next, candle);
        refreshIndicators.run();
        proxy.onEvent(TradeEvent.bar(jobId, candle));
        lastTimestamp = next;
        log.info("PAPER live advanced: timestamp={} close={} balance={}", next, candle.getClose(),
                runtime.getBroker().getBalance());
        for (int i = 1; i < newer.size(); i++) {
            Long dropped = newer.get(i);
            Candle droppedCandle = completedBars.get(dropped);
            klines.put(dropped, droppedCandle);
            refreshIndicators.run();
            lastTimestamp = dropped;
            log.info("PAPER live dropped disconnect catch-up bar: timestamp={}", dropped);
        }
        return 1;
    }

}
