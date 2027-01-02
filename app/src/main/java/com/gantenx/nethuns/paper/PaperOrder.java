package com.gantenx.nethuns.paper;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class PaperOrder {

    private long orderId;
    private long t;
    private String side;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal fee;

}
