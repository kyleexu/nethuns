package com.gantenx.nethuns.engine.rule;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class AndRuleTest {

    @Test
    void andRuleRequiresBothSides() {
        Rule alwaysTrue = timestamp -> true;
        Rule alwaysFalse = timestamp -> false;

        assertTrue(alwaysTrue.and(alwaysTrue).isSatisfied(1L));
        assertFalse(alwaysTrue.and(alwaysFalse).isSatisfied(1L));
        assertFalse(alwaysFalse.and(alwaysTrue).isSatisfied(1L));
    }

    @Test
    void orXorAndNotRulesEvaluateOperands() {
        Rule alwaysTrue = timestamp -> true;
        Rule alwaysFalse = timestamp -> false;

        assertTrue(alwaysTrue.or(alwaysFalse).isSatisfied(1L));
        assertTrue(alwaysTrue.xor(alwaysFalse).isSatisfied(1L));
        assertFalse(alwaysTrue.xor(alwaysTrue).isSatisfied(1L));
        assertTrue(alwaysFalse.negation().isSatisfied(1L));
    }
}
