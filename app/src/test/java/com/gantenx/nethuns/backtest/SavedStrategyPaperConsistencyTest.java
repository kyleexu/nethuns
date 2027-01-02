package com.gantenx.nethuns.backtest;

import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.SignalConsistency;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeRuntime;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.execution.BrokerFactory;
import com.gantenx.nethuns.execution.ExecutionSource;

class SavedStrategyPaperConsistencyTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

    @Test
    void savedRuleStrategyMatchesPaperReplay() {
        Map<Long, Candle> klines = risingThenFalling();
        BacktestRequest request = new BacktestRequest();
        request.setStrategy("RULES");
        request.setStrategyName("SMA cross");
        request.setBuyPct(DecimalUtils.of(50));
        request.setSellPct(DecimalUtils.of(100));
        request.setIndicators(smaIndicators());
        request.setEntry(rule("crossUp", "fast", "slow"));
        request.setExit(rule("gt", "fast", 0));
        ExecutorConfig config = ExecutorConfig.defaultConfig().setVerboseLogging(true);
        StrategyCompiler.applyRiskAndSize(request, config);

        CompiledStrategy backtestCompiled = StrategyCompiler.compile(request, klines, config);
        TradeRuntime backtest = new TradeRuntime(QQQ, backtestCompiled.getStrategy(), config,
                BrokerFactory.createBacktest(QQQ, klines, new TradingConfig()));
        TradeRecord backtestRecord = feedAndStop(backtest, klines);

        CompiledStrategy paperCompiled = StrategyCompiler.compile(request, klines, config);
        TradeRuntime paper = new TradeRuntime(QQQ, paperCompiled.getStrategy(), config,
                BrokerFactory.createBarDriven(ExecutionSource.PAPER, new TradingConfig()));
        TradeRecord paperRecord = feedAndStop(paper, klines);

        SignalConsistency.Report report =
                SignalConsistency.compare(backtest.getDecisions(), backtestRecord, paper.getDecisions(), paperRecord);
        assertTrue(report.isConsistent(), String.valueOf(report.getMismatches()));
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

    private static List<IndicatorSpec> smaIndicators() {
        List<IndicatorSpec> indicators = new ArrayList<IndicatorSpec>();
        indicators.add(indicator("fast", 2));
        indicators.add(indicator("slow", 3));
        return indicators;
    }

    private static IndicatorSpec indicator(String id, int period) {
        IndicatorSpec spec = new IndicatorSpec();
        spec.setId(id);
        spec.setType("SMA");
        spec.setPeriod(period);
        spec.setSource("close");
        return spec;
    }

    private static RuleSpec rule(String type, Object left, Object right) {
        RuleSpec spec = new RuleSpec();
        spec.setType(type);
        spec.setLeft(left);
        spec.setRight(right);
        return spec;
    }

    private static Map<Long, Candle> risingThenFalling() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        int[] closes = {10, 9, 8, 9, 12, 14, 13, 10, 9, 11, 12, 8};
        for (int i = 0; i < closes.length; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(closes[i]);
            klines.put(timestamp, new Candle(timestamp, close, close, close, close, DecimalUtils.ONE));
        }
        return klines;
    }
}
