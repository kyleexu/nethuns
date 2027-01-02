package com.gantenx.nethuns.persistence;

import java.math.BigDecimal;
import lombok.Data;

/** `job_order` 表的一行。 */
@Data
public class JobOrderRow {

    private String jobId;
    private long orderId;
    private Long timestamp;
    private String side;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal fee;
    private String broker;
    private String refOrderId;
}
