package com.gantenx.nethuns.commons;

public class AuthNotConfiguredException extends RuntimeException {

    public AuthNotConfiguredException() {
        super("auth is not configured");
    }
}
