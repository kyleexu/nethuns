package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeNew;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;

class PaperLiveSessionTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;

    @Test
    void ingestAdvancesOnlyNewerCompletedBarsAndRefreshesRsi() {
        Map<Long, Candle> liveBars = new TreeMap<>();
        for (int i = 0; i < 8; i++) {
            long timestamp = T1 + i * DAY;
            BigDecimal close = DecimalUtils.of(100 - i);
            liveBars.put(timestamp, new Candle(timestamp, close, close, close, close, DecimalUtils.ONE));
        }

        RsiIndicator rsi = new RsiIndicator(liveBars);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsi, DecimalUtils.of(30));
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsi, DecimalUtils.of(70));
        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("rsi-live", buyRule, sellRule, config);
        TradeEventProxy proxy = new TradeEventProxy();
        proxy.onEvent(TradeEvent.create(new TradeNew("paper-1", TradeMode.PAPER, QQQ, Period.D_1, new TradingConfig(),
                strategy, config, BrokerKind.MOCK)));
        TradeRuntime runtime = proxy.runtime("paper-1");
        PaperLiveSession session = new PaperLiveSession(proxy, "paper-1", liveBars, () -> {
            rsi.refresh();
            buyRule.refresh();
            sellRule.refresh();
        });

        session.warmup();
        int warmedDecisions = runtime.getDecisions().size();
        assertEquals(0, warmedDecisions);
        assertTrue(DecimalUtils.isZero(runtime.getBroker().snapshot(QQQ).getQuantity(QQQ)));

        Map<Long, Candle> sameBars = new LinkedHashMap<>(liveBars);
        assertEquals(0, session.ingest(sameBars));
        assertEquals(warmedDecisions, runtime.getDecisions().size());

        long next = T1 + 8 * DAY;
        Map<Long, Candle> withNext = new LinkedHashMap<>(liveBars);
        BigDecimal nextClose = DecimalUtils.of(90);
        withNext.put(next, new Candle(next, nextClose, nextClose, nextClose, nextClose, DecimalUtils.ONE));
        assertEquals(1, session.ingest(withNext));
        assertEquals(next, session.getLastTimestamp());
        assertEquals(warmedDecisions + 1, runtime.getDecisions().size());
        assertNotNull(rsi.getValue(next));
        assertEquals(0, session.ingest(withNext));
    }

    @Test
    void ingestDropsDisconnectCatchUpBarsAfterTheNextCompletedBar() {
        Map<Long, Candle> liveBars = new TreeMap<Long, Candle>();
        for (int i = 0; i < 8; i++) {
            long timestamp = T1 + i * DAY;
            BigDecimal close = DecimalUtils.of(100 - i);
            liveBars.put(timestamp, new Candle(timestamp, close, close, close, close, DecimalUtils.ONE));
        }
        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("rsi-live",
                new CrossedDownIndicatorRule(new RsiIndicator(liveBars), DecimalUtils.of(30)),
                new CrossedUpIndicatorRule(new RsiIndicator(liveBars), DecimalUtils.of(70)), config);
        TradeEventProxy proxy = new TradeEventProxy();
        proxy.onEvent(TradeEvent.create(new TradeNew("paper-2", TradeMode.PAPER, QQQ, Period.D_1, new TradingConfig(),
                strategy, config, BrokerKind.MOCK)));
        TradeRuntime runtime = proxy.runtime("paper-2");
        PaperLiveSession session = new PaperLiveSession(proxy, "paper-2", liveBars, () -> {
        });
        session.warmup();

        long next = T1 + 8 * DAY;
        long catchUp = T1 + 9 * DAY;
        Map<Long, Candle> withGapFill = new LinkedHashMap<Long, Candle>(liveBars);
        withGapFill.put(next, new Candle(next, DecimalUtils.of(90), DecimalUtils.of(90), DecimalUtils.of(90),
                DecimalUtils.of(90), DecimalUtils.ONE));
        withGapFill.put(catchUp, new Candle(catchUp, DecimalUtils.of(89), DecimalUtils.of(89), DecimalUtils.of(89),
                DecimalUtils.of(89), DecimalUtils.ONE));

        assertEquals(1, session.ingest(withGapFill));
        assertEquals(catchUp, session.getLastTimestamp());
        assertEquals(1, runtime.getDecisions().size());
        assertEquals(0, session.ingest(withGapFill));
    }

}
