package com.gantenx.nethuns.model.indicator;

import lombok.Data;

@Data
public class NamedItem {

    private String id;
    private String name;

    public NamedItem() {}

    public NamedItem(String id, String name) {
        this.id = id;
        this.name = name;
    }

}
