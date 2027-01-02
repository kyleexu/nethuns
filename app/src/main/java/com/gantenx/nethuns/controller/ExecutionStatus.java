package com.gantenx.nethuns.controller;

import lombok.Data;

@Data
public class ExecutionStatus {

    private String source;
    private boolean liveOrdersImplemented;
    private boolean paperSupported;

}
