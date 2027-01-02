package com.gantenx.nethuns.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigurationProperties(prefix = "nethuns.auth")
public class AuthProperties {

    private String username = "";
    private String password = "";
    private int tokenHours = 24;
    private boolean claimOrphanTokens = true;

}
