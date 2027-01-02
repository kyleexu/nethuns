package com.gantenx.nethuns.persistence;

import java.math.BigDecimal;
import lombok.Data;

/** `fee_template` 表的一行。 */
@Data
public class FeeTemplateRow {

    private String id;
    private String name;
    private String market;
    private String feeMode;
    private BigDecimal feeValue;
    private Long createdAt;
    private Long updatedAt;
}
