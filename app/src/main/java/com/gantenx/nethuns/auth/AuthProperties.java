package com.gantenx.nethuns.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "nethuns.auth")
public class AuthProperties {

    private String username = "";
    private String password = "";
    private int tokenHours = 24;
    private boolean claimOrphanTokens = true;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getTokenHours() {
        return tokenHours;
    }

    public void setTokenHours(int tokenHours) {
        this.tokenHours = tokenHours;
    }

    public boolean isClaimOrphanTokens() {
        return claimOrphanTokens;
    }

    public void setClaimOrphanTokens(boolean claimOrphanTokens) {
        this.claimOrphanTokens = claimOrphanTokens;
    }
}
