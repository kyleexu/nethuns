package com.gantenx.nethuns.model.fee;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class FeeTemplateWriteRequest {

    private String name;
    private String market;
    private String feeMode;
    private BigDecimal feeValue;

}
