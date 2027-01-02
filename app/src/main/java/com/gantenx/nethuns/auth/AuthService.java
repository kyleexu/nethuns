package com.gantenx.nethuns.auth;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import javax.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    static final int MAX_SESSIONS = 3;

    private final JdbcTemplate jdbc;
    private final AuthProperties properties;

    public AuthService(JdbcTemplate jdbc, AuthProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @PostConstruct
    public void prepare() {
        seedConfiguredAccount();
        if (properties.isClaimOrphanTokens()) {
            claimOrphanTokens();
        }
    }

    public boolean configured() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM account", Integer.class);
        return count != null && count.intValue() > 0;
    }

    public synchronized LoginResponse login(String username, String password) {
        seedConfiguredAccount();
        if (!configured()) {
            throw new AuthNotConfiguredException();
        }
        String user = username == null ? "" : username.trim();
        String pass = password == null ? "" : password;
        if (user.isEmpty() || pass.isEmpty()) {
            throw new IllegalArgumentException("username and password are required");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, password_hash FROM account WHERE username = ?", user);
        String stored = rows.isEmpty() ? null : String.valueOf(rows.get(0).get("password_hash"));
        if (!PasswordHashes.matchesOrDummy(pass, stored)) {
            throw new UnauthorizedException("invalid username or password");
        }
        long accountId = ((Number) rows.get(0).get("id")).longValue();
        purgeExpired();
        String token = newToken();
        long now = System.currentTimeMillis();
        long expiresAt = now + tokenTtlMs();
        jdbc.update("INSERT INTO auth_token (token, expires_at, created_at, account_id) VALUES (?, ?, ?, ?)", token,
                Long.valueOf(expiresAt), Long.valueOf(now), Long.valueOf(accountId));
        int displaced = dropOldestSessions(accountId);
        return new LoginResponse(token, expiresAt, displaced > 0);
    }

    public boolean valid(String token) {
        if (!configured() || token == null || token.isEmpty()) {
            return false;
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT expires_at, account_id FROM auth_token WHERE token = ?", token);
        if (rows.isEmpty()) {
            return false;
        }
        long expiresAt = ((Number) rows.get(0).get("expires_at")).longValue();
        if (expiresAt <= System.currentTimeMillis()) {
            jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
            return false;
        }
        Object accountId = rows.get(0).get("account_id");
        if (accountId != null) {
            Integer accounts = jdbc.queryForObject("SELECT COUNT(*) FROM account WHERE id = ?", Integer.class,
                    accountId);
            if (accounts == null || accounts.intValue() == 0) {
                return false;
            }
        }
        return true;
    }

    public long expiresAt(String token) {
        List<Long> rows = jdbc.query("SELECT expires_at FROM auth_token WHERE token = ?",
                (rs, rowNum) -> Long.valueOf(rs.getLong("expires_at")), token);
        return rows.isEmpty() ? 0L : rows.get(0).longValue();
    }

    public void logout(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
    }

    public void purgeExpired() {
        jdbc.update("DELETE FROM auth_token WHERE expires_at <= ?", Long.valueOf(System.currentTimeMillis()));
    }

    private void seedConfiguredAccount() {
        String username = properties.getUsername() == null ? "" : properties.getUsername().trim();
        String password = properties.getPassword() == null ? "" : properties.getPassword();
        if (username.isEmpty() || password.isEmpty()) {
            return;
        }
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM account WHERE username = ?", Integer.class, username);
        if (count != null && count.intValue() > 0) {
            return;
        }
        jdbc.update("INSERT INTO account (username, password_hash, created_at) VALUES (?, ?, ?)", username,
                PasswordHashes.hash(password), Long.valueOf(System.currentTimeMillis()));
    }

    private void claimOrphanTokens() {
        String username = properties.getUsername() == null ? "" : properties.getUsername().trim();
        if (username.isEmpty()) {
            return;
        }
        List<Long> ids = jdbc.query("SELECT id FROM account WHERE username = ?",
                (rs, rowNum) -> Long.valueOf(rs.getLong("id")), username);
        if (ids.isEmpty()) {
            return;
        }
        jdbc.update("UPDATE auth_token SET account_id = ? WHERE account_id IS NULL", ids.get(0));
    }

    private int dropOldestSessions(long accountId) {
        List<String> tokens = jdbc.query(
                "SELECT token FROM auth_token WHERE account_id = ? AND expires_at > ? ORDER BY COALESCE(created_at, 0), token",
                (rs, rowNum) -> rs.getString("token"), Long.valueOf(accountId),
                Long.valueOf(System.currentTimeMillis()));
        int extra = tokens.size() - MAX_SESSIONS;
        for (int i = 0; i < extra; i++) {
            jdbc.update("DELETE FROM auth_token WHERE token = ?", tokens.get(i));
        }
        return extra;
    }

    private long tokenTtlMs() {
        int hours = properties.getTokenHours() <= 0 ? 24 : properties.getTokenHours();
        return hours * 60L * 60L * 1000L;
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (int i = 0; i < bytes.length; i++) {
            hex.append(String.format("%02x", Integer.valueOf(bytes[i] & 0xff)));
        }
        return hex.toString();
    }
}
