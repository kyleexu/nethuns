package com.gantenx.nethuns.auth;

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

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isDisplacedOtherSessions() {
        return displacedOtherSessions;
    }

    public void setDisplacedOtherSessions(boolean displacedOtherSessions) {
        this.displacedOtherSessions = displacedOtherSessions;
    }
}
