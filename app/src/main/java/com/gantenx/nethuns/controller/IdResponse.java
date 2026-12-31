package com.gantenx.nethuns.controller;

public class IdResponse {

    private String id;

    public static IdResponse of(String id) {
        IdResponse body = new IdResponse();
        body.setId(id);
        return body;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
}
