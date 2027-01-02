package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
import com.gantenx.nethuns.commons.enums.BrokerKind;
import com.gantenx.nethuns.commons.enums.TradeMode;

class TradeEventProxyTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long T1 = 1_704_067_200_000L;
    private static final long T2 = T1 + 24L * 3600 * 1000;

    @Test
    void newCreatesTaskAndLaterEventsAreDispatched() {
        TradeEventProxy proxy = new TradeEventProxy();
        proxy.onEvent(TradeEvent.create(created("job-1")));
        proxy.onEvent(TradeEvent.warm("job-1", candle(T1, 10)));
        proxy.onEvent(TradeEvent.bar("job-1", candle(T2, 11)));
        proxy.onEvent(TradeEvent.stop("job-1"));

        TradeRuntime runtime = proxy.runtime("job-1");
        assertTrue(runtime.isStopped());
        assertEquals(1, runtime.getDecisions().size());
        proxy.release("job-1");
        assertThrows(IllegalStateException.class, () -> proxy.runtime("job-1"));
    }

    @Test
    void duplicateNewAndEventsBeforeNewAreIntercepted() {
        TradeEventProxy proxy = new TradeEventProxy();
        assertThrows(IllegalStateException.class, () -> proxy.onEvent(TradeEvent.bar("job-1", candle(T1, 10))));
        proxy.onEvent(TradeEvent.create(created("job-1")));
        assertThrows(IllegalStateException.class, () -> proxy.onEvent(TradeEvent.create(created("job-1"))));
        assertTrue(proxy.created("job-1"));
    }

    private static TradeNew created(String jobId) {
        return new TradeNew(jobId, TradeMode.PAPER, QQQ, Period.D_1, new TradingConfig(), hold(),
                ExecutorConfig.defaultConfig(), BrokerKind.MOCK);
    }

    private static TradingStrategy hold() {
        return new TradingStrategy() {
            @Override
            public String getName() {
                return "hold";
            }

            @Override
            public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
                return TradingDecision.hold("hold");
            }
        };
    }

    private static Candle candle(long timestamp, int price) {
        return new Candle(timestamp, DecimalUtils.of(price), DecimalUtils.of(price), DecimalUtils.of(price),
                DecimalUtils.of(price), DecimalUtils.ONE);
    }
}
