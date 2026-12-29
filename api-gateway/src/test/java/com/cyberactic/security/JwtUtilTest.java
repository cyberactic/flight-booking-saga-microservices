package com.cyberactic.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil();

    @Test
    void generateToken_createsValidTokenWithExpectedClaims() {
        String token = jwtUtil.generateToken("John", "ROLE_USER");

        assertNotNull(token);
        assertTrue(jwtUtil.isTokenValid(token));

        Claims claims = jwtUtil.extractAllClaims(token);
        assertEquals("John", claims.getSubject());
        assertEquals("ROLE_USER", claims.get("role", String.class));
    }

    @Test
    void isTokenValid_whenTokenTamperedOrMalformed_returnsFalse() {
        String validToken = jwtUtil.generateToken("John", "ROLE_USER");
        String tamperedToken = validToken.substring(0, validToken.length() - 2) + "xx";

        assertFalse(jwtUtil.isTokenValid(tamperedToken));
        assertFalse(jwtUtil.isTokenValid("invalid.jwt.token"));
    }
}
