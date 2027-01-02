package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Summary {

    private BigDecimal initialBalance;
    private BigDecimal finalBalance;
    private BigDecimal returnPct;
    private BigDecimal fees;
    private int orderCount;
    private int tradeCount;
    private int winCount;
    private int lossCount;
    private BigDecimal winRate;
    private BigDecimal buyHoldReturnPct;
    private BigDecimal maxDrawdownPct;

}
