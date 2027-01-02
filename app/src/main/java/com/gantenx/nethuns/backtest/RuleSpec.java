package com.gantenx.nethuns.backtest;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RuleSpec {

    private String op;
    private List<RuleSpec> rules;
    private RuleSpec rule;
    private String type;
    private Object left;
    private Object right;

}
