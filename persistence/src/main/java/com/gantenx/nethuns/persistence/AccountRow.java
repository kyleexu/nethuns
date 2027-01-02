package com.gantenx.nethuns.persistence;

import lombok.Data;

/** `account` 表的一行。 */
@Data
public class AccountRow {

    private long id;
    private String username;
    private String passwordHash;
    private long createdAt;
}
