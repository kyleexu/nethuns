package com.gantenx.nethuns.engine.executor;

import com.gantenx.nethuns.commons.model.Candle;
import lombok.Getter;

/**
 * 代理接收的事件。New、warmup bar、交易 bar 和停止都走这一类。
 */
@Getter
public final class TradeEvent {

    public enum Type {
        NEW,
        WARM,
        BAR,
        STOP
    }

    private final Type type;
    private final String jobId;
    private final Candle candle;
    private final TradeNew created;

    private TradeEvent(Type type, String jobId, Candle candle, TradeNew created) {
        this.type = type;
        this.jobId = jobId;
        this.candle = candle;
        this.created = created;
    }

    public static TradeEvent neu(TradeNew created) {
        if (created == null) {
            throw new IllegalArgumentException("New event is required");
        }
        return new TradeEvent(Type.NEW, created.getJobId(), null, created);
    }

    public static TradeEvent warm(Candle candle) {
        return warm(null, candle);
    }

    public static TradeEvent warm(String jobId, Candle candle) {
        return of(Type.WARM, jobId, candle);
    }

    public static TradeEvent bar(Candle candle) {
        return bar(null, candle);
    }

    public static TradeEvent bar(String jobId, Candle candle) {
        return of(Type.BAR, jobId, candle);
    }

    public static TradeEvent stop() {
        return stop(null);
    }

    public static TradeEvent stop(String jobId) {
        return new TradeEvent(Type.STOP, jobId, null, null);
    }

    private static TradeEvent of(Type type, String jobId, Candle candle) {
        if (candle == null) {
            throw new IllegalArgumentException("Candle is required for " + type);
        }
        return new TradeEvent(type, jobId, candle, null);
    }
}
