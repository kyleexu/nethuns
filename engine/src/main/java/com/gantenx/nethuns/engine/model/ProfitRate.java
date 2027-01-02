package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Symbol;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfitRate {
    private Symbol symbol;
    private BigDecimal startPrice;
    private BigDecimal endPrice;
    private BigDecimal rate;
    private long days;

}
