package com.gantenx.nethuns.strategy.service;

import com.gantenx.nethuns.strategy.model.RuleSpec;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import com.gantenx.nethuns.engine.indicator.base.Indicator;
import com.gantenx.nethuns.engine.rule.CrossedDownIndicatorRule;
import com.gantenx.nethuns.engine.rule.CrossedUpIndicatorRule;
import com.gantenx.nethuns.engine.rule.IsFallingRule;
import com.gantenx.nethuns.engine.rule.IsRisingRule;
import com.gantenx.nethuns.engine.rule.OverIndicatorRule;
import com.gantenx.nethuns.engine.rule.OverOrEqualIndicatorRule;
import com.gantenx.nethuns.engine.rule.Rule;
import com.gantenx.nethuns.engine.rule.UnderIndicatorRule;
import com.gantenx.nethuns.engine.rule.UnderOrEqualIndicatorRule;

/**
 * Compiles AND/OR/NOT rule trees against an already registered {@link IndicatorBook}.
 */
final class RuleCompiler {

    private RuleCompiler() {}

    static Rule compile(IndicatorBook book, RuleSpec spec) {
        if (spec == null) {
            throw new IllegalArgumentException("rule is required");
        }
        if (spec.getOp() != null && !spec.getOp().trim().isEmpty()) {
            String op = spec.getOp().trim().toLowerCase(Locale.ROOT);
            if ("not".equals(op)) {
                return compile(book, spec.getRule()).negation();
            }
            List<RuleSpec> children = spec.getRules();
            if (children == null || children.isEmpty()) {
                throw new IllegalArgumentException("rule group needs at least one condition");
            }
            Rule combined = compile(book, children.get(0));
            for (int i = 1; i < children.size(); i++) {
                Rule next = compile(book, children.get(i));
                if ("all".equals(op) || "and".equals(op)) {
                    combined = combined.and(next);
                } else if ("any".equals(op) || "or".equals(op)) {
                    combined = combined.or(next);
                } else {
                    throw new IllegalArgumentException("unsupported rule op: " + spec.getOp());
                }
            }
            return combined;
        }
        String type = spec.getType() == null ? "" : spec.getType().trim().toLowerCase(Locale.ROOT);
        if ("rising".equals(type) || "falling".equals(type)) {
            Indicator<BigDecimal> left = book.resolveOperand(spec.getLeft());
            return "rising".equals(type) ? new IsRisingRule(left) : new IsFallingRule(left);
        }
        Indicator<BigDecimal> left = book.resolveOperand(spec.getLeft());
        Indicator<BigDecimal> right = book.resolveOperand(spec.getRight());
        if ("crossup".equals(type) || "cross_up".equals(type)) {
            return new CrossedUpIndicatorRule(left, right);
        }
        if ("crossdown".equals(type) || "cross_down".equals(type)) {
            return new CrossedDownIndicatorRule(left, right);
        }
        if ("gt".equals(type) || "over".equals(type)) {
            return new OverIndicatorRule(left, right);
        }
        if ("lt".equals(type) || "under".equals(type)) {
            return new UnderIndicatorRule(left, right);
        }
        if ("gte".equals(type)) {
            return new OverOrEqualIndicatorRule(left, right);
        }
        if ("lte".equals(type)) {
            return new UnderOrEqualIndicatorRule(left, right);
        }
        throw new IllegalArgumentException("unsupported rule type: " + spec.getType());
    }
}
