package com.gantenx.nethuns.engine.executor;

/**
 * 消费执行事件。调用方只通过这个接口把事件交给执行器。
 */
public interface TradeEventConsumer {

    void onEvent(TradeEvent event);
}
