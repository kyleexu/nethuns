package com.gantenx.nethuns.commons.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Time {

    private long timestamp;

    public Time(long timestamp) {
        this.timestamp = timestamp;
    }

}
