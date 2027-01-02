package com.gantenx.nethuns.backtest;

import java.math.BigDecimal;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BacktestRequest {

    private String symbol;
    private String startDate = "20240101";
    private String endDate = "20241001";
    private String period = "1d";
    private String strategy = "RSI";
    private String strategyId;
    private String strategyName;
    private BigDecimal rsiBuy = DecimalUtils.of(30);
    private BigDecimal rsiSell = DecimalUtils.of(70);
    private Integer rsiPeriod;
    private BigDecimal initialBalance;
    private String feeTemplateId;
    private String feeTemplateName;
    private String feeMode;
    private BigDecimal feeValue;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private BigDecimal trailStopPct;
    private List<IndicatorSpec> indicators;
    private RuleSpec entry;
    private RuleSpec exit;

    public boolean hasRuleSpec() {
        return entry != null || exit != null || (indicators != null && !indicators.isEmpty());
    }
}
