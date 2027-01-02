package com.gantenx.nethuns.model.auth;

import lombok.Data;

@Data
public class LoginResponse {

    private String token;
    private long expiresAt;
  private boolean displacedOtherSessions;

    public LoginResponse() {}

    public LoginResponse(String token, long expiresAt, boolean displacedOtherSessions) {
        this.token = token;
        this.expiresAt = expiresAt;
        this.displacedOtherSessions = displacedOtherSessions;
    }

}
