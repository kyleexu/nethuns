package com.gantenx.nethuns.execution;

import java.util.Map;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.execution.binance.BinanceBroker;
import com.gantenx.nethuns.execution.futu.FutuBroker;

/**
 * 按执行源创建具体 Broker。engine 只依赖 Broker 接口，不直接构造这些实现。
 */
public final class BrokerFactory {

    private BrokerFactory() {}

    public static Broker createBacktest(Symbol symbol, Map<Long, Candle> klineMap) {
        return createBacktest(symbol, klineMap, new TradingConfig());
    }

    public static Broker createBacktest(Symbol symbol, Map<Long, Candle> klineMap, TradingConfig config) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol is required");
        }
        if (klineMap == null || klineMap.isEmpty()) {
            throw new IllegalArgumentException("Kline map cannot be null or empty");
        }
        return new LedgerBroker(config == null ? new TradingConfig() : config);
    }

    public static Broker createBarDriven(ExecutionSource source) {
        return createBarDriven(source, new TradingConfig());
    }

    public static Broker createBarDriven(ExecutionSource source, TradingConfig config) {
        if (source == null) {
            throw new IllegalArgumentException("Execution source is required");
        }
        switch (source) {
            case PAPER:
                return new LedgerBroker(config == null ? new TradingConfig() : config);
            case BINANCE:
                return new BinanceBroker();
            case FUTU:
                return new FutuBroker();
            default:
                throw new IllegalArgumentException("Bar-driven execution does not support " + source);
        }
    }
}
