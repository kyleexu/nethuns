package com.gantenx.nethuns.fee;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FeeTemplateWriteRequest {

    private String name;
    private String market;
    private String feeMode;
    private BigDecimal feeValue;

}
