package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Symbol;

import lombok.Data;

@Data
public class ProfitRate {
    private Symbol symbol;
    private BigDecimal startPrice;
    private BigDecimal endPrice;
    private BigDecimal rate;
    private long days;

}
