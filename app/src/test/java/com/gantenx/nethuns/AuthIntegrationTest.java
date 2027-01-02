package com.gantenx.nethuns;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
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
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper mapper;

    @AfterEach
    void removeTestTokens() {
        jdbc.update("DELETE FROM auth_token WHERE token = ?", "expired-token");
    }

    @Test
    void rejectsApiCallsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/symbols")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("unauthorized"));
        mockMvc.perform(get("/api/stream").param("symbol", "QQQUSD")).andExpect(status().isUnauthorized());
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
        jdbc.update("INSERT INTO auth_token (token, expires_at) VALUES (?, ?)", "expired-token",
                Long.valueOf(System.currentTimeMillis() - 1000L));
        mockMvc.perform(get("/api/symbols").header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized());
        Integer left = jdbc.queryForObject("SELECT COUNT(*) FROM auth_token WHERE token = ?", Integer.class,
                "expired-token");
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(0), left);
    }
}
