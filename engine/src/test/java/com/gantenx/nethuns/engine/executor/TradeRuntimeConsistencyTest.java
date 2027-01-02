package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeRuntimeConsistencyTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;

    @Test
    void sharedRuntimeFillsOnTheNextOpenAfterTheCloseSignal() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, candle(T3, 30, 30, 30, 30, 1));

        TradeRuntime runtime = new TradeRuntime(QQQ, breakoutStrategy(klines), quietConfig(),
                new LedgerBroker(new TradingConfig()));
        TradeRecord record = feedAndStop(runtime, klines);

        assertEquals(2, runtime.getDecisions().size());
        assertEquals(T1, runtime.getDecisions().get(0).getSignalTime());
        assertEquals(T2, runtime.getDecisions().get(0).getFillTime());
        assertEquals(T2, runtime.getDecisions().get(1).getSignalTime());
        assertEquals(T3, runtime.getDecisions().get(1).getFillTime());
        assertEquals(T3, record.getOrders().get(0).getTimestamp());
        assertTrue(DecimalUtils.eq(DecimalUtils.of(30), record.getOrders().get(0).getPrice()));
    }

    @Test
    void warmupBarsDoNotCreateDecisionsOrFills() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, candle(T2, 11, 20, 11, 20, 1));

        TradeRuntime runtime =
                new TradeRuntime(QQQ, breakoutStrategy(klines), quietConfig(), new LedgerBroker(new TradingConfig()));
        runtime.onEvent(TradeEvent.warm(klines.get(T1)));
        runtime.onEvent(TradeEvent.warm(klines.get(T2)));

        assertTrue(runtime.getDecisions().isEmpty());
        assertTrue(DecimalUtils.isZero(runtime.getBroker().snapshot(QQQ).getQuantity(QQQ)));
    }

    private static TradeRecord feedAndStop(TradeRuntime runtime, Map<Long, Candle> klines) {
        List<Long> timestamps = new ArrayList<Long>(klines.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            if (runtime.isStopped()) {
                break;
            }
            runtime.onEvent(TradeEvent.bar(klines.get(timestamp)));
        }
        runtime.onEvent(TradeEvent.stop());
        return runtime.getTradeRecord();
    }

    private static Candle candle(long timestamp, long open, long high, long low, long close, long volume) {
        return new Candle(timestamp, open, high, low, close, volume);
    }

    private static ExecutorConfig quietConfig() {
        return ExecutorConfig.defaultConfig().setVerboseLogging(true);
    }

    private static TradingStrategy breakoutStrategy(final Map<Long, Candle> klines) {
        return new TradingStrategy() {
            @Override
            public String getName() {
                return "close-breakout";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                Candle candle = klines.get(timestamp);
                if (DecimalUtils.gt(candle.getClose(), DecimalUtils.of(15))
                        && DecimalUtils.le(account.getQuantity(symbol), DecimalUtils.ZERO)) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "close breakout");
                }
                return TradingDecision.hold("wait");
            }
        };
    }
}
