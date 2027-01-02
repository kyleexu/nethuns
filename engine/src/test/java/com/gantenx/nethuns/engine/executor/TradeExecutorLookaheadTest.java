package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeExecutorLookaheadTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;

    @Test
    void signalOnCloseIsFilledAtNextOpen() {
        Map<Long, Candle> klines = new LinkedHashMap<>();
        klines.put(T1, new Candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, new Candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, new Candle(T3, 30, 30, 30, 30, 1));

        TradingStrategy strategy = new TradingStrategy() {
            @Override
            public String getName() {
                return "close-breakout";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                Candle candle = klines.get(timestamp);
                if (DecimalUtils.gt(candle.getClose(), DecimalUtils.of(15)) && DecimalUtils.le(account.getQuantity(symbol), DecimalUtils.ZERO)) {
                    return TradingDecision.buy(Proportion.PROPORTION_OF_100, "close breakout");
                }
                return TradingDecision.hold("wait");
            }
        };

        TradeRuntime runtime = new TradeRuntime(QQQ, strategy, quietConfig(), new LedgerBroker(new TradingConfig()));
        runtime.onEvent(TradeEvent.bar(klines.get(T1)));
        runtime.onEvent(TradeEvent.bar(klines.get(T2)));
        runtime.onEvent(TradeEvent.bar(klines.get(T3)));
        runtime.onEvent(TradeEvent.stop());
        TradeRecord record = runtime.getTradeRecord();

        assertFalse(record.getOrders().isEmpty());
        Order buyOrder = record.getOrders().get(0);
        assertEquals(T3, buyOrder.getTimestamp());
        assertEquals(0, DecimalUtils.of(30).compareTo(buyOrder.getPrice()));
    }

    private static ExecutorConfig quietConfig() {
        return ExecutorConfig.defaultConfig().setVerboseLogging(true);
    }
}
