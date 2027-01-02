package com.gantenx.nethuns.engine.executor;

import com.gantenx.nethuns.commons.model.Candle;

import lombok.Getter;

/**
 * 执行器消费的事件。warmup bar、交易 bar 和停止都走这一类。
 */
@Getter
public final class TradeEvent {

    public enum Type {
        WARM,
        BAR,
        STOP
    }

    private static final TradeEvent STOP = new TradeEvent(Type.STOP, null);

    private final Type type;
    private final Candle candle;

    private TradeEvent(Type type, Candle candle) {
        this.type = type;
        this.candle = candle;
    }

    public static TradeEvent warm(Candle candle) {
        return of(Type.WARM, candle);
    }

    public static TradeEvent bar(Candle candle) {
        return of(Type.BAR, candle);
    }

    public static TradeEvent stop() {
        return STOP;
    }

    private static TradeEvent of(Type type, Candle candle) {
        if (candle == null) {
            throw new IllegalArgumentException("Candle is required for " + type);
        }
        return new TradeEvent(type, candle);
    }
}
