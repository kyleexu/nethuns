package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.executor.strategy.TradingStrategy;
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
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("rsi-live", buyRule, sellRule, config);
        TradeRuntime runtime =
                new TradeRuntime(QQQ, strategy, config, BrokerFactory.createBarDriven(ExecutionSource.PAPER));
        PaperLiveSession session = new PaperLiveSession(runtime, liveBars, () -> {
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
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("rsi-live",
                new CrossedDownIndicatorRule(new RsiIndicator(liveBars), DecimalUtils.of(30)),
                new CrossedUpIndicatorRule(new RsiIndicator(liveBars), DecimalUtils.of(70)), config);
        TradeRuntime runtime =
                new TradeRuntime(QQQ, strategy, config, BrokerFactory.createBarDriven(ExecutionSource.PAPER));
        PaperLiveSession session = new PaperLiveSession(runtime, liveBars, () -> {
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

    @Test
    void maxTradeCountStopsFurtherPaperBars() {
        Map<Long, Candle> liveBars = new TreeMap<Long, Candle>();
        liveBars.put(T1, new Candle(T1, DecimalUtils.of(10), DecimalUtils.of(10), DecimalUtils.of(10), DecimalUtils.of(10),
                DecimalUtils.ONE));
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true).setMaxTradeCount(1);
        TradeRuntime runtime = new TradeRuntime(QQQ, new AlwaysBuyStrategy(), config,
                BrokerFactory.createBarDriven(ExecutionSource.PAPER));
        PaperLiveSession session = new PaperLiveSession(runtime, liveBars, () -> {
        });
        session.warmup();

        long t2 = T1 + DAY;
        long t3 = t2 + DAY;
        long t4 = t3 + DAY;
        Map<Long, Candle> bar2 = new LinkedHashMap<Long, Candle>(liveBars);
        bar2.put(t2, new Candle(t2, DecimalUtils.of(11), DecimalUtils.of(11), DecimalUtils.of(11), DecimalUtils.of(11),
                DecimalUtils.ONE));
        assertEquals(1, session.ingest(bar2));
        assertEquals(1, runtime.getDecisions().size());

        Map<Long, Candle> bar3 = new LinkedHashMap<Long, Candle>(bar2);
        bar3.put(t3, new Candle(t3, DecimalUtils.of(12), DecimalUtils.of(12), DecimalUtils.of(12), DecimalUtils.of(12),
                DecimalUtils.ONE));
        assertEquals(1, session.ingest(bar3));
        assertTrue(runtime.isStopped());

        Map<Long, Candle> bar4 = new LinkedHashMap<Long, Candle>(bar3);
        bar4.put(t4, new Candle(t4, DecimalUtils.of(13), DecimalUtils.of(13), DecimalUtils.of(13), DecimalUtils.of(13),
                DecimalUtils.ONE));
        assertEquals(0, session.ingest(bar4));
        assertEquals(t3, session.getLastTimestamp());
    }

    private static final class AlwaysBuyStrategy implements TradingStrategy {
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
    }
}
