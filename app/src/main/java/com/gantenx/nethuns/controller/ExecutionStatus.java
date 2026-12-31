package com.gantenx.nethuns.controller;

public class ExecutionStatus {

    private String source;
    private boolean liveOrdersImplemented;
    private boolean paperSupported;

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public boolean isLiveOrdersImplemented() {
        return liveOrdersImplemented;
    }

    public void setLiveOrdersImplemented(boolean liveOrdersImplemented) {
        this.liveOrdersImplemented = liveOrdersImplemented;
    }

    public boolean isPaperSupported() {
        return paperSupported;
    }

    public void setPaperSupported(boolean paperSupported) {
        this.paperSupported = paperSupported;
    }
}
