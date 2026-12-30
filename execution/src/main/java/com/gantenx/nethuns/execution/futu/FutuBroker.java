package com.gantenx.nethuns.execution.futu;

import com.gantenx.nethuns.execution.live.UnimplementedLiveBroker;

/**
 * Futu 券商执行。当前只占位，不会向 Futu 发送订单。
 */
public class FutuBroker extends UnimplementedLiveBroker {

    public FutuBroker() {
        super("Futu");
    }
}
