package com.mov.transport.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtUtil {

    private static final Duration LIFETIME = Duration.ofHours(8);

    private final Key key;

    public JwtUtil(@Value("${jwt.secret:}") String secret) {
        if (secret.isBlank()) {
            // A random key is safe by default. A key in source control would let anyone forge an admin token.
            key = Keys.secretKeyFor(SignatureAlgorithm.HS256);
            LoggerFactory.getLogger(JwtUtil.class)
                    .warn("JWT_SECRET is not set. Using a temporary key, so logins end when the server restarts.");
        } else {
            key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }

    public String generateToken(String email, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(email)
                .claim("role", role)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plus(LIFETIME)))
                .signWith(key)
                .compact();
    }

    /** Throws JwtException when the token is forged, expired or malformed. */
    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
    }
}
