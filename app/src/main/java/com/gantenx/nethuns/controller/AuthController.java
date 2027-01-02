package com.gantenx.nethuns.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.auth.AuthFilter;
import com.gantenx.nethuns.auth.AuthService;
import com.gantenx.nethuns.model.auth.LoginRequest;
import com.gantenx.nethuns.model.auth.LoginResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        String username = request == null ? null : request.getUsername();
        String password = request == null ? null : request.getPassword();
        return auth.login(username, password);
    }

    @GetMapping("/session")
    public Map<String, Object> session(HttpServletRequest request) {
        String token = AuthFilter.tokenOf(request);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("ok", Boolean.TRUE);
        body.put("expiresAt", Long.valueOf(auth.expiresAt(token)));
        return body;
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        auth.logout(AuthFilter.tokenOf(request));
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("ok", Boolean.TRUE);
        return body;
    }
}
