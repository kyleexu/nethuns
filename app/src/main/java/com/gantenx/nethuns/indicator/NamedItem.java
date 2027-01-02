package com.gantenx.nethuns.indicator;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NamedItem {

    private String id;
    private String name;

    public NamedItem() {}

    public NamedItem(String id, String name) {
        this.id = id;
        this.name = name;
    }

}
