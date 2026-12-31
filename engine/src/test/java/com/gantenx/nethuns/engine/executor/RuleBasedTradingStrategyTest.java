package com.gantenx.nethuns.engine.executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.math.BigDecimal;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.strategy.RuleBasedTradingStrategy;
import com.gantenx.nethuns.engine.executor.strategy.TradingDecision;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.rule.Rule;

class RuleBasedTradingStrategyTest {

    @Test
    void sellsBeforeCheckingAddOnBuys() {
        ExecutorConfig config = ExecutorConfig.defaultConfig().setDefaultBuyProportion(Proportion.PROPORTION_OF_50)
                .setDefaultSellProportion(Proportion.PROPORTION_OF_50);
        RuleBasedTradingStrategy strategy =
                new RuleBasedTradingStrategy(always(true), always(true), config);
        TradingDecision decision = strategy.decide(holding(10, 100, 100), Symbol.QQQUSD, 1L);
        assertTrue(decision.isSell());
        assertEquals(Proportion.PROPORTION_OF_50, decision.getProportion());
    }

    @Test
    void addsToPositionWhenEntryFiresAgainAndCapAllows() {
        ExecutorConfig config = ExecutorConfig.defaultConfig().setDefaultBuyProportion(Proportion.PROPORTION_OF_50)
                .setMaxPositionPercentage(DecimalUtils.of(100));
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy(always(true), always(false), config);
        TradingDecision first = strategy.decide(flat(10000, 100), Symbol.QQQUSD, 1L);
        assertTrue(first.isBuy());
        assertEquals(Proportion.PROPORTION_OF_50, first.getProportion());

        TradingDecision second = strategy.decide(holding(50, 100, 5000), Symbol.QQQUSD, 2L);
        assertTrue(second.isBuy());
        assertEquals(Proportion.PROPORTION_OF_50, second.getProportion());
    }

    @Test
    void addOnUsesAddProportionWhenConfigured() {
        ExecutorConfig config = ExecutorConfig.defaultConfig().setDefaultBuyProportion(Proportion.PROPORTION_OF_50)
                .setDefaultAddProportion(Proportion.PROPORTION_OF_25).setMaxPositionPercentage(DecimalUtils.of(100));
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy(always(true), always(false), config);
        TradingDecision first = strategy.decide(flat(10000, 100), Symbol.QQQUSD, 1L);
        assertTrue(first.isBuy());
        assertEquals(Proportion.PROPORTION_OF_50, first.getProportion());

        TradingDecision second = strategy.decide(holding(50, 100, 5000), Symbol.QQQUSD, 2L);
        assertTrue(second.isBuy());
        assertEquals(Proportion.PROPORTION_OF_25, second.getProportion());
    }

    @Test
    void trailingStopSellsAllAfterDrawdownFromPeak() {
        ExecutorConfig config = ExecutorConfig.defaultConfig().setTrailStopPercentage(DecimalUtils.of(10));
        RuleBasedTradingStrategy strategy = new RuleBasedTradingStrategy(always(false), always(false), config);
        strategy.decide(holding(10, 100, 0), Symbol.QQQUSD, 1L);
        strategy.decide(holding(10, 120, 0), Symbol.QQQUSD, 2L);
        TradingDecision decision = strategy.decide(holding(10, 107, 0), Symbol.QQQUSD, 3L);
        assertTrue(decision.isSell());
        assertEquals(Proportion.PROPORTION_OF_100, decision.getProportion());
    }

    private static Rule always(final boolean value) {
        return new Rule() {
            @Override
            public boolean isSatisfied(long timestamp) {
                return value;
            }
        };
    }

    private static AccountSnapshot flat(long cash, long price) {
        return new AccountSnapshot(DecimalUtils.of(cash), Symbol.QQQUSD, DecimalUtils.ZERO, DecimalUtils.of(price),
                Collections.<Position>emptyList());
    }

    private static AccountSnapshot holding(long quantity, long price, long cash) {
        BigDecimal qty = DecimalUtils.of(quantity);
        BigDecimal px = DecimalUtils.of(price);
        Position position = new Position(Symbol.QQQUSD, 1L, px, qty, 1L);
        return new AccountSnapshot(DecimalUtils.of(cash), Symbol.QQQUSD, qty, px, Collections.singletonList(position));
    }
}
