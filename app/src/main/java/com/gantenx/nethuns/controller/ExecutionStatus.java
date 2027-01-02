package com.gantenx.nethuns.controller;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExecutionStatus {

    private String source;
    private boolean liveOrdersImplemented;
    private boolean paperSupported;

}
