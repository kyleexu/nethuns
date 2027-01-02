package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.engine.model.TradeRecord;

class TradeRuntimeMaxTradeCountTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + DAY;
    private static final long T3 = T2 + DAY;
    private static final long T4 = T3 + DAY;

    @Test
    void maxTradeCountAdvancesTheNextBarThenStopsFurtherBars() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, new Candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, new Candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, new Candle(T3, 30, 30, 30, 30, 1));
        klines.put(T4, new Candle(T4, 40, 41, 40, 41, 1));

        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true).setMaxTradeCount(1);
        LedgerBroker broker = new LedgerBroker(new TradingConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, alwaysBuy(klines), config, broker);

        runtime.onEvent(TradeEvent.bar(klines.get(T1)));
        runtime.onEvent(TradeEvent.bar(klines.get(T2)));
        runtime.onEvent(TradeEvent.bar(klines.get(T3)));
        assertTrue(runtime.isStopped());
        assertEquals(1, runtime.getDecisions().size());
        assertThrows(IllegalStateException.class, () -> runtime.onEvent(TradeEvent.bar(klines.get(T4))));

        runtime.onEvent(TradeEvent.stop());
        TradeRecord record = runtime.getTradeRecord();
        assertEquals(0, DecimalUtils.of(30).compareTo(record.getStopPrice()));
        assertTrue(DecimalUtils.gt(broker.currentQuantity(QQQ), DecimalUtils.ZERO));
    }

    @Test
    void maxTradeCountZeroDoesNotStopFurtherBars() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        klines.put(T1, new Candle(T1, 10, 10, 10, 10, 1));
        klines.put(T2, new Candle(T2, 11, 20, 11, 20, 1));
        klines.put(T3, new Candle(T3, 30, 30, 30, 30, 1));

        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true).setMaxTradeCount(0);
        LedgerBroker broker = new LedgerBroker(new TradingConfig());
        TradeRuntime runtime = new TradeRuntime(QQQ, alwaysBuy(klines), config, broker);

        runtime.onEvent(TradeEvent.bar(klines.get(T1)));
        runtime.onEvent(TradeEvent.bar(klines.get(T2)));
        runtime.onEvent(TradeEvent.bar(klines.get(T3)));
        assertEquals(2, runtime.getDecisions().size());
        assertFalse(runtime.isStopped());
    }

    private static TradingStrategy alwaysBuy(final Map<Long, Candle> klines) {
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
