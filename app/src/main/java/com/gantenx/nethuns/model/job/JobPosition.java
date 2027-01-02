package com.gantenx.nethuns.model.job;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class JobPosition {

    private long orderId;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal buyFee;
    private long t;
}
