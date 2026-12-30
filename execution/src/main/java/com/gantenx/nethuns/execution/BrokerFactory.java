package com.gantenx.nethuns.execution;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.SimulatedBroker;
import com.gantenx.nethuns.execution.binance.BinanceBroker;
import com.gantenx.nethuns.execution.futu.FutuBroker;
import com.gantenx.nethuns.execution.paper.PaperBroker;

/**
 * 按执行源创建具体 Broker。engine 只依赖 Broker 接口，不直接构造这些实现。
 */
public final class BrokerFactory {

    private BrokerFactory() {}

    public static Broker createBacktest(Symbol symbol, Map<Long, Candle> klineMap) {
        List<Long> timestamps = klineMap.keySet().stream().sorted().collect(Collectors.toList());
        return new SimulatedBroker(timestamps, Collections.singletonMap(symbol, klineMap));
    }

    public static Broker createBarDriven(ExecutionSource source) {
        if (source == null) {
            throw new IllegalArgumentException("Execution source is required");
        }
        switch (source) {
            case PAPER:
                return new PaperBroker();
            case BINANCE:
                return new BinanceBroker();
            case FUTU:
                return new FutuBroker();
            default:
                throw new IllegalArgumentException("Bar-driven execution does not support " + source);
        }
    }
}
