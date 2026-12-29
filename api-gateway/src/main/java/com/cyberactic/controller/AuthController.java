package com.cyberactic.controller;

import com.cyberactic.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final JwtUtil jwtUtil;

    public AuthController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    public record LoginRequest(String username, String password) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if ("John".equals(request.username()) && "password123".equals(request.password())) {
            String token = jwtUtil.generateToken("John", "ROLE_USER");
            return ResponseEntity.ok(Map.of(
                    "username", "John",
                    "role", "ROLE_USER",
                    "token", token
            ));
        }
        if ("admin".equals(request.username()) && "admin123".equals(request.password())) {
            String token = jwtUtil.generateToken("admin", "ROLE_ADMIN");
            return ResponseEntity.ok(Map.of(
                    "username", "admin",
                    "role", "ROLE_ADMIN",
                    "token", token
            ));
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Invalid username or password"));
    }
}
