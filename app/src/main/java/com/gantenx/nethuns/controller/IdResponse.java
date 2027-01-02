package com.gantenx.nethuns.controller;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IdResponse {

    private String id;

    public static IdResponse of(String id) {
        IdResponse body = new IdResponse();
        body.setId(id);
        return body;
    }

}
