package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeRuntimeStopTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;

    @Test
    void stopKeepsQuantityAndValuesAtLastClose() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, new Candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, new Candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, new Candle(T3, 30, 32, 30, 31, 1));

        TradingConfig trading = new TradingConfig(DecimalUtils.of(10000), FeeMode.RATE, DecimalUtils.of("0.001"),
                DecimalUtils.EPSILON);
        LedgerBroker broker = new LedgerBroker(trading);
        TradeRuntime runtime = new TradeRuntime(QQQ, breakoutStrategy(klines), quietConfig(), broker);
        runtime.onEvent(TradeEvent.bar(klines.get(T1)));
        runtime.onEvent(TradeEvent.bar(klines.get(T2)));
        runtime.onEvent(TradeEvent.bar(klines.get(T3)));
        runtime.onEvent(TradeEvent.stop());
        TradeRecord record = runtime.getTradeRecord();

        assertTrue(DecimalUtils.gt(broker.currentQuantity(QQQ), DecimalUtils.ZERO));
        assertEquals(0, DecimalUtils.of(31).compareTo(record.getStopPrice()));
        assertTrue(DecimalUtils.eq(broker.currentQuantity(QQQ), record.getQuantity()));
        assertTrue(DecimalUtils.isPositive(record.getPositionValue()));
        assertTrue(DecimalUtils.isPositive(record.getEstimatedCloseFee()));
        assertTrue(record.getPaperClosePnl() != null);
        assertTrue(DecimalUtils.eq(record.getBalance(),
                DecimalUtils.subtract(DecimalUtils.add(record.getCash(), record.getPositionValue()),
                        record.getEstimatedCloseFee())));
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
