package com.gantenx.nethuns.execution.binance;

import com.gantenx.nethuns.execution.live.UnimplementedLiveBroker;

/**
 * Binance 交易所执行。当前只占位，不会向 Binance 发送订单。
 */
public class BinanceBroker extends UnimplementedLiveBroker {

    public BinanceBroker() {
        super("Binance");
    }
}
