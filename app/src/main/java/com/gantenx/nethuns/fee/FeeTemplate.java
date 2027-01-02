package com.gantenx.nethuns.fee;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FeeTemplate {

    private String id;
    private String name;
    private String market;
    private String feeMode;
    private BigDecimal feeValue;
    private Long createdAt;
    private Long updatedAt;

}
