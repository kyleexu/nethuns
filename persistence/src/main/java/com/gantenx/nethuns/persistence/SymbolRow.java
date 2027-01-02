package com.gantenx.nethuns.persistence;

import lombok.Data;

/** `symbol` 表的一行。 */
@Data
public class SymbolRow {

    private String symbol;
    private String base;
    private String quote;
    private String source;
    private String periods;
    private int sortOrder;
    private int enabled;
    private String displayName;
}
