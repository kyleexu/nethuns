package com.gantenx.nethuns.backtest;

import java.util.List;

public class RuleSpec {

    private String op;
    private List<RuleSpec> rules;
    private RuleSpec rule;
    private String type;
    private Object left;
    private Object right;

    public String getOp() {
        return op;
    }

    public void setOp(String op) {
        this.op = op;
    }

    public List<RuleSpec> getRules() {
        return rules;
    }

    public void setRules(List<RuleSpec> rules) {
        this.rules = rules;
    }

    public RuleSpec getRule() {
        return rule;
    }

    public void setRule(RuleSpec rule) {
        this.rule = rule;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Object getLeft() {
        return left;
    }

    public void setLeft(Object left) {
        this.left = left;
    }

    public Object getRight() {
        return right;
    }

    public void setRight(Object right) {
        this.right = right;
    }
}
