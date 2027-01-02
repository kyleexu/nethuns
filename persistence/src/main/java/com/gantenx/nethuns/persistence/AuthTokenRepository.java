package com.gantenx.nethuns.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** `auth_token` 表查询。 */
@Repository
public class AuthTokenRepository {

    private final JdbcTemplate jdbc;

    public AuthTokenRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(AuthTokenRow token) {
        jdbc.update("INSERT INTO auth_token (token, expires_at, created_at, account_id) VALUES (?, ?, ?, ?)",
                token.getToken(), Long.valueOf(token.getExpiresAt()), token.getCreatedAt(), token.getAccountId());
    }

    public AuthTokenRow find(String token) {
        List<AuthTokenRow> rows = jdbc.query(
                "SELECT token, expires_at, created_at, account_id FROM auth_token WHERE token = ?", mapper(), token);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void delete(String token) {
        jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
    }

    public void deleteExpired(long now) {
        jdbc.update("DELETE FROM auth_token WHERE expires_at <= ?", Long.valueOf(now));
    }

    public void claimOrphans(long accountId) {
        jdbc.update("UPDATE auth_token SET account_id = ? WHERE account_id IS NULL", Long.valueOf(accountId));
    }

    public List<String> listActive(long accountId, long now) {
        return jdbc.query(
                "SELECT token FROM auth_token WHERE account_id = ? AND expires_at > ? ORDER BY COALESCE(created_at, 0), token",
                (rs, rowNum) -> rs.getString("token"), Long.valueOf(accountId), Long.valueOf(now));
    }

    private static RowMapper<AuthTokenRow> mapper() {
        return new RowMapper<AuthTokenRow>() {
            @Override
            public AuthTokenRow mapRow(ResultSet rs, int rowNum) throws SQLException {
                AuthTokenRow token = new AuthTokenRow();
                token.setToken(rs.getString("token"));
                token.setExpiresAt(rs.getLong("expires_at"));
                token.setCreatedAt(Columns.longValue(rs, "created_at"));
                token.setAccountId(Columns.longValue(rs, "account_id"));
                return token;
            }
        };
    }
}
