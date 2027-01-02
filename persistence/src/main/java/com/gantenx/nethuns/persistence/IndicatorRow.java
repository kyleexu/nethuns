package com.gantenx.nethuns.persistence;

import lombok.Data;

/** `indicator` 表的一行。 */
@Data
public class IndicatorRow {

    private String id;
    private String name;
    private String kind;
    private String specJson;
    private int builtin;
    private long createdAt;
    private long updatedAt;
}
