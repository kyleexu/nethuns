package com.gantenx.nethuns.controller.model;

import lombok.Data;

@Data
public class IdResponse {

    private String id;

    public static IdResponse of(String id) {
        IdResponse body = new IdResponse();
        body.setId(id);
        return body;
    }

}
