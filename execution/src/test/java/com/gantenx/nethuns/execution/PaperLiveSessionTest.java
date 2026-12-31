package com.gantenx.nethuns.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.PaperRuntime;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.indicator.RsiIndicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;

class PaperLiveSessionTest {

    private static final long DAY = 24L * 3600 * 1000;
    private static final long T1 = 1_704_067_200_000L;

    @Test
    void ingestAdvancesOnlyNewerCompletedBarsAndRefreshesRsi() {
        Map<Long, Candle> liveBars = new TreeMap<>();
        for (int i = 0; i < 8; i++) {
            long timestamp = T1 + i * DAY;
            double close = 100.0 - i;
            liveBars.put(timestamp, new Candle(timestamp, close, close, close, close, 1.0));
        }

        RsiIndicator rsi = new RsiIndicator(liveBars);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsi, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsi, 70.0d);
        ExecutorConfig config = ExecutorConfig.defaultConfig().setAutoExport(false).setGenerateChart(false)
                .setVerboseLogging(true);
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy("rsi-live", buyRule, sellRule, config);
        PaperRuntime runtime =
                new PaperRuntime(Symbol.QQQUSD, strategy, config, BrokerFactory.createBarDriven(ExecutionSource.PAPER));
        PaperLiveSession session = new PaperLiveSession(runtime, liveBars, () -> {
            rsi.refresh();
            buyRule.refresh();
            sellRule.refresh();
        });

        session.warmup();
        int warmedDecisions = runtime.getDecisions().size();
        assertEquals(0, warmedDecisions);
        assertEquals(0.0, runtime.getBroker().snapshot(Symbol.QQQUSD).getQuantity(Symbol.QQQUSD));

        Map<Long, Candle> sameBars = new LinkedHashMap<>(liveBars);
        assertEquals(0, session.ingest(sameBars));
        assertEquals(warmedDecisions, runtime.getDecisions().size());

        long next = T1 + 8 * DAY;
        Map<Long, Candle> withNext = new LinkedHashMap<>(liveBars);
        withNext.put(next, new Candle(next, 90.0, 90.0, 90.0, 90.0, 1.0));
        assertEquals(1, session.ingest(withNext));
        assertEquals(next, session.getLastTimestamp());
        assertEquals(warmedDecisions + 1, runtime.getDecisions().size());
        assertNotNull(rsi.getValue(next));
        assertEquals(0, session.ingest(withNext));
    }
}
