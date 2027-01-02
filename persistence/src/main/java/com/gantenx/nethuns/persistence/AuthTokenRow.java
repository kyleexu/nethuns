package com.gantenx.nethuns.persistence;

import lombok.Data;

/** `auth_token` 表的一行。 */
@Data
public class AuthTokenRow {

    private String token;
    private long expiresAt;
    private Long createdAt;
    private Long accountId;
}
