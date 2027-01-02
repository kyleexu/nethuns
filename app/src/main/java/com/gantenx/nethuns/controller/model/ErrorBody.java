package com.gantenx.nethuns.controller.model;

import lombok.Data;

@Data
public class ErrorBody {

    private String error;

    public static ErrorBody of(String error) {
        ErrorBody body = new ErrorBody();
        body.setError(error);
        return body;
    }

}
