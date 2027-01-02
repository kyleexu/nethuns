package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.commons.enums.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeRuntimeTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final String JOB_ID = "runtime";
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;
    private static final long T4 = T3 + DAY;

    @Test
    void closeSignalFillsAtNextOpen() {
        Map<Long, Candle> klines = bars(
                candle(T1, 10, 10, 10, 10),
                candle(T2, 11, 20, 11, 20),
                candle(T3, 30, 30, 30, 30));
        TradeRuntime runtime = runtime(klines, ExecutorConfig.defaultConfig(), new LedgerBroker(new TradingConfig()));
        feed(runtime, klines);
        runtime.onEvent(TradeEvent.stop(JOB_ID));
        TradeRecord record = runtime.getTradeRecord();

        assertEquals(2, runtime.getDecisions().size());
        assertEquals(T2, runtime.getDecisions().get(0).getFillTime());
        assertEquals(T3, runtime.getDecisions().get(1).getFillTime());
        Order buy = record.getOrders().get(0);
        assertEquals(T3, buy.getTimestamp());
        assertEquals(0, DecimalUtils.of(30).compareTo(buy.getPrice()));
    }

    @Test
    void warmupDoesNotDecideOrFill() {
        Map<Long, Candle> klines = bars(candle(T1, 10, 10, 10, 10), candle(T2, 11, 20, 11, 20));
        TradeRuntime runtime = runtime(klines, ExecutorConfig.defaultConfig(), new LedgerBroker(new TradingConfig()));
        runtime.onEvent(TradeEvent.warm(JOB_ID, klines.get(T1)));
        runtime.onEvent(TradeEvent.warm(JOB_ID, klines.get(T2)));

        assertTrue(runtime.getDecisions().isEmpty());
        assertTrue(DecimalUtils.isZero(runtime.getBroker().snapshot(QQQ).getQuantity(QQQ)));
    }

    @Test
    void stopValuesOpenQuantityAtLastClose() {
        Map<Long, Candle> klines = bars(
                candle(T1, 10, 10, 10, 10),
                candle(T2, 11, 20, 11, 20),
                candle(T3, 30, 32, 30, 31));
        LedgerBroker broker = new LedgerBroker(
                new TradingConfig(DecimalUtils.of(10000), FeeMode.RATE, DecimalUtils.of("0.001"), DecimalUtils.EPSILON));
        TradeRuntime runtime = runtime(klines, ExecutorConfig.defaultConfig(), broker);
        feed(runtime, klines);
        runtime.onEvent(TradeEvent.stop(JOB_ID));
        TradeRecord record = runtime.getTradeRecord();

        assertTrue(DecimalUtils.gt(broker.currentQuantity(QQQ), DecimalUtils.ZERO));
        assertEquals(0, DecimalUtils.of(31).compareTo(record.getStopPrice()));
        assertTrue(DecimalUtils.eq(record.getBalance(), DecimalUtils.subtract(
                DecimalUtils.add(record.getCash(), record.getPositionValue()), record.getEstimatedCloseFee())));
    }

    @Test
    void maxTradeCountStopsFurtherBars() {
        Map<Long, Candle> klines = bars(
                candle(T1, 10, 10, 10, 10),
                candle(T2, 11, 20, 11, 20),
                candle(T3, 30, 30, 30, 30),
                candle(T4, 40, 41, 40, 41));
        ExecutorConfig config = ExecutorConfig.defaultConfig().setMaxTradeCount(1);
        LedgerBroker broker = new LedgerBroker(new TradingConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, alwaysBuy(), config, broker);
        runtime.onEvent(TradeEvent.bar(JOB_ID, klines.get(T1)));
        runtime.onEvent(TradeEvent.bar(JOB_ID, klines.get(T2)));
        runtime.onEvent(TradeEvent.bar(JOB_ID, klines.get(T3)));

        assertTrue(runtime.isStopped());
        assertEquals(1, runtime.getDecisions().size());
        assertThrows(IllegalStateException.class, () -> runtime.onEvent(TradeEvent.bar(JOB_ID, klines.get(T4))));
        runtime.onEvent(TradeEvent.stop(JOB_ID));
        assertEquals(0, DecimalUtils.of(30).compareTo(runtime.getTradeRecord().getStopPrice()));
        assertTrue(DecimalUtils.gt(broker.currentQuantity(QQQ), DecimalUtils.ZERO));
    }

    private static TradeRuntime runtime(Map<Long, Candle> klines, ExecutorConfig config, LedgerBroker broker) {
        return new TradeRuntime(QQQ, breakout(klines), config, broker);
    }

    private static void feed(TradeRuntime runtime, Map<Long, Candle> klines) {
        for (Candle candle : klines.values()) {
            runtime.onEvent(TradeEvent.bar(JOB_ID, candle));
        }
    }

    private static Map<Long, Candle> bars(Candle... candles) {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        for (Candle candle : candles) {
            klines.put(candle.getTimestamp(), candle);
        }
        return klines;
    }

    private static Candle candle(long timestamp, long open, long high, long low, long close) {
        return new Candle(timestamp, open, high, low, close, 1);
    }

    private static TradingStrategy breakout(final Map<Long, Candle> klines) {
        return new TradingStrategy() {
            @Override
            public String getName() {
                return "close-breakout";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                if (DecimalUtils.gt(klines.get(timestamp).getClose(), DecimalUtils.of(15))
                        && DecimalUtils.le(account.getQuantity(symbol), DecimalUtils.ZERO)) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "close breakout");
                }
                return TradingDecision.hold("wait");
            }
        };
    }

    private static TradingStrategy alwaysBuy() {
        return new TradingStrategy() {
            @Override
            public String getName() {
                return "always-buy";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                if (DecimalUtils.le(account.getQuantity(symbol), DecimalUtils.ZERO)) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "buy");
                }
                return TradingDecision.hold("wait");
            }
        };
    }
}
