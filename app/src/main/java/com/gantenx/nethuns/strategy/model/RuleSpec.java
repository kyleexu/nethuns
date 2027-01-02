package com.gantenx.nethuns.strategy.model;

import java.util.List;

import lombok.Data;

@Data
public class RuleSpec {

    private String op;
    private List<RuleSpec> rules;
    private RuleSpec rule;
    private String type;
    private Object left;
    private Object right;

}
