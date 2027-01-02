package com.gantenx.nethuns.commons.model;

import lombok.Data;

@Data
public class Time {

    private long timestamp;

    public Time(long timestamp) {
        this.timestamp = timestamp;
    }

}
