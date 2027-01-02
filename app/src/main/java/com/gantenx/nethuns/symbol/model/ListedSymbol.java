package com.gantenx.nethuns.symbol.model;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class ListedSymbol {

    private String symbol;
    private String base;
    private String quote;
    private String source;
    private List<String> periods = new ArrayList<String>();
    private boolean enabled = true;
    private String displayName = "";

    public void setPeriods(List<String> periods) {
        this.periods = periods == null ? new ArrayList<String>() : periods;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName == null ? "" : displayName;
    }
}
