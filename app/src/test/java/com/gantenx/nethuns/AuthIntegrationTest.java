package com.gantenx.nethuns;

import com.gantenx.nethuns.auth.AuthService;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private AuthService auth;

    private List<Map<String, Object>> savedTokens = new ArrayList<Map<String, Object>>();

    @BeforeEach
    void snapshotTokens() {
        auth.prepare();
        savedTokens = jdbc.queryForList("SELECT token, expires_at, created_at, account_id FROM auth_token");
    }

    @AfterAll
    void removeTestAccount() {
        jdbc.update("DELETE FROM auth_token WHERE account_id IN (SELECT id FROM account WHERE username = ?)",
                "nethuns-test");
        jdbc.update("DELETE FROM account WHERE username = ?", "nethuns-test");
    }

    @AfterEach
    void restoreTokens() {
        Set<String> keep = new HashSet<String>();
        for (Map<String, Object> row : savedTokens) {
            keep.add(String.valueOf(row.get("token")));
        }
        List<String> current = jdbc.query("SELECT token FROM auth_token", (rs, rowNum) -> rs.getString("token"));
        for (String token : current) {
            if (!keep.contains(token)) {
                jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
            }
        }
        for (Map<String, Object> row : savedTokens) {
            String token = String.valueOf(row.get("token"));
            Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM auth_token WHERE token = ?", Integer.class, token);
            if (count == null || count.intValue() == 0) {
                jdbc.update("INSERT INTO auth_token (token, expires_at, created_at, account_id) VALUES (?, ?, ?, ?)",
                        token, row.get("expires_at"), row.get("created_at"), row.get("account_id"));
            } else {
                jdbc.update("UPDATE auth_token SET expires_at = ?, created_at = ?, account_id = ? WHERE token = ?",
                        row.get("expires_at"), row.get("created_at"), row.get("account_id"), token);
            }
        }
        jdbc.update("DELETE FROM auth_token WHERE token = ?", "expired-token");
    }

    @Test
    void rejectsApiCallsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/symbols")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("unauthorized"));
        mockMvc.perform(get("/api/stream").param("symbol", "QQQ")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginIssuesTokenThatExpiresInOneDay() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"nethuns-test\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid username or password"));

        long before = System.currentTimeMillis();
        MvcResult login = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"nethuns-test\",\"password\":\"nethuns-test-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.expiresAt").value(greaterThan(before + 23L * 60L * 60L * 1000L)))
                .andReturn();
        JsonNode body = mapper.readTree(login.getResponse().getContentAsString());
        String token = body.get("token").asText();
        long expiresAt = body.get("expiresAt").asLong();
        org.junit.jupiter.api.Assertions.assertTrue(expiresAt <= before + 24L * 60L * 60L * 1000L + 5000L);

        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/session").header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        mockMvc.perform(get("/api/symbols").param("access_token", token)).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        jdbc.update("DELETE FROM auth_token WHERE token = ?", token);
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        Long accountId = jdbc.queryForObject("SELECT id FROM account WHERE username = ?", Long.class, "nethuns-test");
        jdbc.update("INSERT INTO auth_token (token, expires_at, created_at, account_id) VALUES (?, ?, ?, ?)",
                "expired-token", Long.valueOf(System.currentTimeMillis() - 1000L),
                Long.valueOf(System.currentTimeMillis() - 2000L), accountId);
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized());
        Integer left = jdbc.queryForObject("SELECT COUNT(*) FROM auth_token WHERE token = ?", Integer.class,
                "expired-token");
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(0), left);
    }

    @Test
    void fourthLoginExpiresTheOldestToken() throws Exception {
        Long accountId = jdbc.queryForObject("SELECT id FROM account WHERE username = ?", Long.class, "nethuns-test");
        jdbc.update("UPDATE auth_token SET created_at = 1 WHERE account_id = ? AND expires_at > ?", accountId,
                Long.valueOf(System.currentTimeMillis()));
        String[] tokens = new String[4];
        for (int i = 0; i < tokens.length; i++) {
            org.springframework.test.web.servlet.ResultActions chain = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"nethuns-test\",\"password\":\"nethuns-test-password\"}"))
                    .andExpect(status().isOk());
            if (i == tokens.length - 1) {
                chain.andExpect(jsonPath("$.displacedOtherSessions").value(true));
            }
            MvcResult login = chain.andReturn();
            tokens[i] = mapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
            Thread.sleep(20L);
        }

        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + tokens[0]))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + tokens[1])).andExpect(status().isOk());
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + tokens[2])).andExpect(status().isOk());
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer " + tokens[3])).andExpect(status().isOk());

        Integer live = jdbc.queryForObject(
                "SELECT COUNT(*) FROM auth_token WHERE account_id = ? AND expires_at > ?", Integer.class, accountId,
                Long.valueOf(System.currentTimeMillis()));
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(3), live);
        String stored = jdbc.queryForObject("SELECT password_hash FROM account WHERE username = ?", String.class,
                "nethuns-test");
        org.junit.jupiter.api.Assertions.assertTrue(stored != null && stored.startsWith("pbkdf2$"));
        org.junit.jupiter.api.Assertions.assertFalse(stored.contains("nethuns-test-password"));
    }
}
