package com.gantenx.nethuns.paper;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class PaperPosition {

    private long orderId;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal buyFee;
    private long t;

}
