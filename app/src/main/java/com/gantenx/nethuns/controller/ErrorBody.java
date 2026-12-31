package com.gantenx.nethuns.controller;

public class ErrorBody {

    private String error;

    public static ErrorBody of(String error) {
        ErrorBody body = new ErrorBody();
        body.setError(error);
        return body;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
