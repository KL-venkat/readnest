// Purpose: issue and validate short-lived signed access tokens.
package com.readnest.auth.service;

import com.readnest.common.security.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private final String secret;
    private final Duration accessTokenTtl;
    private SecretKey signingKey;

    public JwtService(
            @Value("${readnest.jwt.secret}") String secret,
            @Value("${readnest.jwt.access-token-ttl}") Duration accessTokenTtl
    ) {
        this.secret = secret;
        this.accessTokenTtl = accessTokenTtl;
    }

    @PostConstruct
    void initializeKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes.");
        }
        signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String createAccessToken(String email, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .signWith(signingKey)
                .compact();
    }

    public Claims parseAccessToken(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }
}
