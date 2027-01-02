package com.gantenx.nethuns.auth;

import com.gantenx.nethuns.config.AuthProperties;
import com.gantenx.nethuns.model.auth.LoginResponse;
import java.security.SecureRandom;
import java.util.List;
import javax.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.persistence.AccountRow;
import com.gantenx.nethuns.persistence.AuthTokenRow;
import com.gantenx.nethuns.commons.UnauthorizedException;
import com.gantenx.nethuns.commons.AuthNotConfiguredException;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    static final int MAX_SESSIONS = 3;

    private final com.gantenx.nethuns.persistence.AccountRepository accountTable;
    private final com.gantenx.nethuns.persistence.AuthTokenRepository tokenTable;
    private final AuthProperties properties;

    public AuthService(JdbcTemplate jdbc, AuthProperties properties) {
        this.accountTable = new com.gantenx.nethuns.persistence.AccountRepository(jdbc);
        this.tokenTable = new com.gantenx.nethuns.persistence.AuthTokenRepository(jdbc);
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
        return accountTable.count() > 0;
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
        AccountRow account = accountTable.findByUsername(user);
        String passwordHash = account == null ? null : account.getPasswordHash();
        if (!PasswordHashes.matchesOrDummy(pass, passwordHash)) {
            throw new UnauthorizedException("invalid username or password");
        }
        long accountId = account.getId();
        purgeExpired();
        String token = newToken();
        long now = System.currentTimeMillis();
        long expiresAt = now + tokenTtlMs();
        AuthTokenRow authToken = new AuthTokenRow();
        authToken.setToken(token);
        authToken.setExpiresAt(expiresAt);
        authToken.setCreatedAt(Long.valueOf(now));
        authToken.setAccountId(Long.valueOf(accountId));
        tokenTable.insert(authToken);
        int displaced = dropOldestSessions(accountId);
        return new LoginResponse(token, expiresAt, displaced > 0);
    }

    public boolean valid(String token) {
        if (!configured() || token == null || token.isEmpty()) {
            return false;
        }
        AuthTokenRow authToken = tokenTable.find(token);
        if (authToken == null) {
            return false;
        }
        if (authToken.getExpiresAt() <= System.currentTimeMillis()) {
            tokenTable.delete(token);
            return false;
        }
        Long accountId = authToken.getAccountId();
        if (accountId != null && accountTable.countById(accountId.longValue()) == 0) {
            return false;
        }
        return true;
    }

    public long expiresAt(String token) {
        AuthTokenRow authToken = tokenTable.find(token);
        return authToken == null ? 0L : authToken.getExpiresAt();
    }

    public void logout(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        tokenTable.delete(token);
    }

    public void purgeExpired() {
        tokenTable.deleteExpired(System.currentTimeMillis());
    }

    private void seedConfiguredAccount() {
        String username = properties.getUsername() == null ? "" : properties.getUsername().trim();
        String password = properties.getPassword() == null ? "" : properties.getPassword();
        if (username.isEmpty() || password.isEmpty()) {
            return;
        }
        if (accountTable.countByUsername(username) > 0) {
            return;
        }
        accountTable.insert(username, PasswordHashes.hash(password), System.currentTimeMillis());
    }

    private void claimOrphanTokens() {
        String username = properties.getUsername() == null ? "" : properties.getUsername().trim();
        if (username.isEmpty()) {
            return;
        }
        AccountRow account = accountTable.findByUsername(username);
        if (account == null) {
            return;
        }
        tokenTable.claimOrphans(account.getId());
    }

    private int dropOldestSessions(long accountId) {
        List<String> sessions = tokenTable.listActive(accountId, System.currentTimeMillis());
        int extra = sessions.size() - MAX_SESSIONS;
        for (int i = 0; i < extra; i++) {
            tokenTable.delete(sessions.get(i));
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
