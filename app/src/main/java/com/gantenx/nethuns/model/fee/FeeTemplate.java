package com.gantenx.nethuns.model.fee;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class FeeTemplate {

    private String id;
    private String name;
    private String market;
    private String feeMode;
    private BigDecimal feeValue;
    private Long createdAt;
    private Long updatedAt;

}
