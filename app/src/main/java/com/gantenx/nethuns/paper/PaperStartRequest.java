package com.gantenx.nethuns.paper;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaperStartRequest {

    private String symbol;
    private String strategyId;
    private String period;
    private Long pollSeconds;
    private BigDecimal initialBalance;
    private String feeTemplateId;
    private String feeMode;
    private BigDecimal feeValue;

}
