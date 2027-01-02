package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `account` 表查询。 */
@Repository
public class AccountRepository {

    private final JdbcTemplate jdbc;

    public AccountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int count() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM account", Integer.class);
        return count == null ? 0 : count.intValue();
    }

    public int countByUsername(String username) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM account WHERE username = ?", Integer.class, username);
        return count == null ? 0 : count.intValue();
    }

    public int countById(long id) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM account WHERE id = ?", Integer.class, Long.valueOf(id));
        return count == null ? 0 : count.intValue();
    }

    public AccountRow findByUsername(String username) {
        List<AccountRow> rows = jdbc.query("SELECT id, username, password_hash, created_at FROM account WHERE username = ?",
                mapper(), username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insert(String username, String passwordHash, long createdAt) {
        jdbc.update("INSERT INTO account (username, password_hash, created_at) VALUES (?, ?, ?)", username, passwordHash,
                Long.valueOf(createdAt));
    }

    private static RowMapper<AccountRow> mapper() {
        return (rs, rowNum) -> {
            AccountRow account = new AccountRow();
            account.setId(rs.getLong("id"));
            account.setUsername(rs.getString("username"));
            account.setPasswordHash(rs.getString("password_hash"));
            account.setCreatedAt(rs.getLong("created_at"));
            return account;
        };
    }
}
