package com.gantenx.nethuns.strategy.model;

import java.math.BigDecimal;
import java.util.List;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import lombok.Data;

/**
 * 策略编译和运行用的入参。由保存的策略补齐指标、规则和仓位。
 */
@Data
public class StrategyRun {

    private String symbol;
    private String startDate;
    private String endDate;
    private String period;
    private String strategy;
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
