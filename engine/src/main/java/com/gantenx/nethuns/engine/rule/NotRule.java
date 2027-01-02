package com.gantenx.nethuns.engine.rule;

import lombok.Getter;

@Getter
public class NotRule extends AbstractRule {

    private final Rule ruleToNegate;

    public NotRule(Rule ruleToNegate) {
        this.ruleToNegate = ruleToNegate;
    }

    @Override
    public void refresh() {
        ruleToNegate.refresh();
    }

    @Override
    public boolean isSatisfied(long timestamp) {
        final boolean satisfied = !ruleToNegate.isSatisfied(timestamp);
        traceIsSatisfied(timestamp, satisfied);
        return satisfied;
    }

}
