package com.gantenx.nethuns.engine.rule;

import lombok.Getter;

/**
 * An AND combination of two {@link Rule rules}.
 *
 * <p>
 * Satisfied when both rules are satisfied.
 *
 * <p>
 * <b>Warning:</b> The second rule is not tested if the first rule is not
 * satisfied.
 */
@Getter
public class AndRule extends AbstractRule {

    private final Rule rule1;
    private final Rule rule2;

    /**
     * Constructor.
     *
     * @param rule1 a trading rule
     * @param rule2 another trading rule
     */
    public AndRule(Rule rule1, Rule rule2) {
        this.rule1 = rule1;
        this.rule2 = rule2;
    }

    @Override
    public void refresh() {
        rule1.refresh();
        rule2.refresh();
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        final boolean satisfied = rule1.isSatisfied(timestamp) && rule2.isSatisfied(timestamp);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }
}
