package com.gantenx.nethuns.strategy.service;

import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.IndicatorSpec;
import com.gantenx.nethuns.strategy.model.RuleSpec;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.model.Position;

class StrategyCompilerTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");

    @Test
    void defaultRequestKeepsRsiCrossRules() {
        CompiledStrategy strategy = StrategyCompiler.compile(new StrategyRun(), fallingKlines(),
                ExecutorConfig.defaultConfig());
        assertEquals("RSI", strategy.getName());
        assertTrue(strategy.getChartIndicators().containsKey("RSI 6"));
        assertFalse(strategy.getChartIndicators().get("RSI 6").isEmpty());
    }

    @Test
    void compilesFormulaScore() {
        StrategyRun score = scoreStrategy();
        CompiledStrategy strategy = StrategyCompiler.compile(score, oscillatingKlines(), ExecutorConfig.defaultConfig());
        assertTrue(strategy.getChartIndicators().containsKey("score · score"));
        Map<Long, BigDecimal> values = strategy.getChartIndicators().get("score · score");
        assertFalse(values.isEmpty());
        for (BigDecimal value : values.values()) {
            assertTrue(DecimalUtils.ge(value, DecimalUtils.ZERO) && DecimalUtils.le(value, DecimalUtils.HUNDRED));
        }
    }

    @Test
    void wholeExpressionFiresOnlyWhenItTurnsTrue() {
        Map<Long, Candle> klines = steppedCloses(90, 105, 106, 120, 140);
        CompiledStrategy strategy = StrategyCompiler.compile(closeStrategy(), klines, ExecutorConfig.defaultConfig());
        Long[] times = klines.keySet().toArray(new Long[0]);
        java.util.Arrays.sort(times);
        boolean[] shouldBuy = {false, true, false, false, false};

        for (int i = 0; i < times.length; i++) {
            BigDecimal close = klines.get(times[i]).getClose();
            TradingDecision decision = strategy.getStrategy().decide(
                    new AccountSnapshot(DecimalUtils.of(10000), QQQ, DecimalUtils.ZERO, close,
                            Collections.<Position>emptyList()),
                    QQQ, times[i]);
            if (shouldBuy[i]) {
                assertTrue(decision.isBuy());
            } else {
                assertTrue(decision.isHold());
            }
        }
    }

    @Test
    void rejectsUnknownIndicatorReference() {
        StrategyRun strategy = new StrategyRun();
        strategy.setIndicators(smaIndicators());
        strategy.setEntry(rule("gt", "missing", 1));
        strategy.setExit(rule("lt", "fast", "slow"));
        assertThrows(IllegalArgumentException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() {
                StrategyCompiler.compile(strategy, risingThenFalling(), ExecutorConfig.defaultConfig());
            }
        });
    }

    private static StrategyRun scoreStrategy() {
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategy("RULES");
        List<IndicatorSpec> indicators = new ArrayList<IndicatorSpec>();
        indicators.add(indicator("rsi", "RSI", 6));
        IndicatorSpec formula = new IndicatorSpec();
        formula.setId("score");
        formula.setType("FORMULA");
        formula.setFormula("score(rsi, 10)");
        indicators.add(formula);
        strategy.setIndicators(indicators);
        strategy.setEntry(rule("gt", "score", 70));
        strategy.setExit(rule("lt", "score", 30));
        return strategy;
    }

    private static StrategyRun closeStrategy() {
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategy("RULES");
        strategy.setIndicators(new ArrayList<IndicatorSpec>());
        strategy.setEntry(allOf(anyOf(rule("gt", "close", 100), rule("gt", "close", 115)), rule("lt", "close", 130)));
        strategy.setExit(rule("lt", "close", 1));
        return strategy;
    }

    private static List<IndicatorSpec> smaIndicators() {
        List<IndicatorSpec> indicators = new ArrayList<IndicatorSpec>();
        indicators.add(indicator("fast", "SMA", 2));
        indicators.add(indicator("slow", "SMA", 3));
        return indicators;
    }

    private static IndicatorSpec indicator(String id, String type, int period) {
        IndicatorSpec spec = new IndicatorSpec();
        spec.setId(id);
        spec.setType(type);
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

    private static RuleSpec anyOf(RuleSpec... rules) {
        RuleSpec spec = new RuleSpec();
        spec.setOp("any");
        spec.setRules(java.util.Arrays.asList(rules));
        return spec;
    }

    private static RuleSpec allOf(RuleSpec... rules) {
        RuleSpec spec = new RuleSpec();
        spec.setOp("all");
        spec.setRules(java.util.Arrays.asList(rules));
        return spec;
    }

    private static Map<Long, Candle> steppedCloses(int... closes) {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        for (int i = 0; i < closes.length; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(closes[i]);
            klines.put(timestamp, new Candle(timestamp, close, close, close, close, DecimalUtils.ONE));
        }
        return klines;
    }

    private static Map<Long, Candle> fallingKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        for (int i = 0; i < 20; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(100 - i);
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000)));
        }
        return klines;
    }

    private static Map<Long, Candle> oscillatingKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        for (int i = 0; i < 40; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal wave = DecimalUtils.of(String.valueOf(Math.sin(i / 3.0)));
            BigDecimal close = DecimalUtils.add(DecimalUtils.of(100), DecimalUtils.add(DecimalUtils.multiply(wave, DecimalUtils.of(8)),
                    DecimalUtils.multiply(DecimalUtils.of(i), DecimalUtils.of("0.2"))));
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000 + i)));
        }
        return klines;
    }

    private static Map<Long, Candle> risingThenFalling() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        int[] closes = {10, 9, 8, 9, 12, 14, 13, 10, 9, 11};
        for (int i = 0; i < closes.length; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(closes[i]);
            klines.put(timestamp, new Candle(timestamp, close, close, close, close, DecimalUtils.ONE));
        }
        return klines;
    }
}
