package com.gantenx.nethuns.engine.executor;

/**
 * 消费执行事件。调用方把事件交给代理，代理再分发给执行器。
 */
public interface TradeEventConsumer {

    void onEvent(TradeEvent event);
}
