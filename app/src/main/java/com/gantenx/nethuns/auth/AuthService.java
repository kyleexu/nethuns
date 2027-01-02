package com.gantenx.nethuns.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.List;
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

    public boolean configured() {
        return notBlank(properties.getUsername()) && notBlank(properties.getPassword());
    }

    public synchronized LoginResponse login(String username, String password) {
        if (!configured()) {
            throw new AuthNotConfiguredException();
        }
        String user = username == null ? "" : username.trim();
        String pass = password == null ? "" : password;
        if (user.isEmpty() || pass.isEmpty()) {
            throw new IllegalArgumentException("username and password are required");
        }
        boolean userOk = sameSecret(user, properties.getUsername().trim());
        boolean passOk = sameSecret(pass, properties.getPassword());
        if (!userOk || !passOk) {
            throw new UnauthorizedException("invalid username or password");
        }
        purgeExpired();
        String token = newToken();
        long now = System.currentTimeMillis();
        long expiresAt = now + tokenTtlMs();
        jdbc.update("INSERT INTO auth_token (token, expires_at, created_at) VALUES (?, ?, ?)", token,
                Long.valueOf(expiresAt), Long.valueOf(now));
        dropOldestSessions();
        return new LoginResponse(token, expiresAt);
    }

    public boolean valid(String token) {
        if (!configured() || token == null || token.isEmpty()) {
            return false;
        }
        List<Long> rows = jdbc.query("SELECT expires_at FROM auth_token WHERE token = ?",
                (rs, rowNum) -> Long.valueOf(rs.getLong("expires_at")), token);
        if (rows.isEmpty()) {
            return false;
        }
        long expiresAt = rows.get(0).longValue();
        if (expiresAt <= System.currentTimeMillis()) {
            jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
            return false;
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

    private void dropOldestSessions() {
        List<String> tokens = jdbc.query(
                "SELECT token FROM auth_token WHERE expires_at > ? ORDER BY COALESCE(created_at, 0), token",
                (rs, rowNum) -> rs.getString("token"), Long.valueOf(System.currentTimeMillis()));
        int extra = tokens.size() - MAX_SESSIONS;
        for (int i = 0; i < extra; i++) {
            jdbc.update("DELETE FROM auth_token WHERE token = ?", tokens.get(i));
        }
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

    private static boolean sameSecret(String left, String right) {
        return MessageDigest.isEqual(sha256(left), sha256(right));
    }

    private static byte[] sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required", e);
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
