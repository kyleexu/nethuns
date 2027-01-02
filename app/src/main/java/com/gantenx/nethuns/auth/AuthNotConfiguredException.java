package com.gantenx.nethuns.auth;

public class AuthNotConfiguredException extends RuntimeException {

    public AuthNotConfiguredException() {
        super("auth is not configured");
    }
}
