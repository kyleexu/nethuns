package com.gantenx.nethuns.engine.manager;

import java.util.ArrayList;
import java.util.List;

/**
 * 时间管理器
 * 负责管理交易时间序列和当前交易时间点
 */
public class TimeManager {

    private final List<Long> timestamps;
    private int currentIndex = -1;

    /**
     * 空时间序列，供账本按行情推进。
     */
    public TimeManager() {
        this.timestamps = new ArrayList<>();
    }

    /**
     * 追加一个更晚的交易时点。
     */
    public void append(long timestamp) {
        if (timestamp <= 0) {
            throw new IllegalArgumentException("Timestamp must be positive: " + timestamp);
        }
        if (!timestamps.isEmpty() && timestamp <= timestamps.get(timestamps.size() - 1)) {
            throw new IllegalArgumentException("Timestamps must be in ascending order");
        }
        timestamps.add(timestamp);
    }

    /**
     * 是否还有下一个交易周期
     *
     * @return true如果还有下一个周期
     */
    private boolean hasNext() {
        return currentIndex + 1 < timestamps.size();
    }

    /**
     * 移动到下一个交易周期
     *
     * @return 下一个时间戳
     * @throws IllegalStateException 如果没有更多的交易周期
     */
    public long next() {
        if (!hasNext()) {
            throw new IllegalStateException("No more trading periods available");
        }
        currentIndex++;
        return timestamps.get(currentIndex);
    }

    /**
     * 获取当前时间戳
     *
     * @return 当前时间戳
     * @throws IllegalStateException 如果交易尚未开始
     */
    public long getCurrentTimestamp() {
        if (currentIndex < 0) {
            throw new IllegalStateException("Trading not started. Call next() first.");
        }
        return timestamps.get(currentIndex);
    }

    public boolean hasStarted() {
        return currentIndex >= 0;
    }
}
