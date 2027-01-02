package com.gantenx.nethuns.controller;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ErrorBody {

    private String error;

    public static ErrorBody of(String error) {
        ErrorBody body = new ErrorBody();
        body.setError(error);
        return body;
    }

}
