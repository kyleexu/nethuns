package com.gantenx.nethuns.persistence;

import java.math.BigDecimal;
import lombok.Data;

/** `strategy` 表的一行。 */
@Data
public class StrategyRow {

    private String id;
    private String name;
    private String specJson;
    private BigDecimal buyPct;
    private BigDecimal addPct;
    private BigDecimal sellPct;
    private BigDecimal maxPositionPct;
    private BigDecimal stopLossPct;
    private BigDecimal takeProfitPct;
    private BigDecimal trailStopPct;
    private long createdAt;
    private long updatedAt;
}
