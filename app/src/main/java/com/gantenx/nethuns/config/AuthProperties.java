package com.gantenx.nethuns.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

@ConfigurationProperties(prefix = "nethuns.auth")
@Data
public class AuthProperties {

    private String username = "";
    private String password = "";
    private int tokenHours = 24;
    private boolean claimOrphanTokens = true;

}
