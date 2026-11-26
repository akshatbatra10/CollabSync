package com.collabsync.backend.security;

import com.collabsync.backend.config.AppProperties;
import com.collabsync.backend.domain.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.util.Date;
import java.util.Optional;

/**
 * Issues and verifies HS256 tokens. The realtime gateway (Go) verifies the same tokens with the
 * same shared secret, so the claim names here are a contract: sub = user id, username = handle.
 */
@Service
public class JwtService {

    static final String USERNAME_CLAIM = "username";
    static final String ISSUER = "collabsync";

    private final SecretKey key;
    private final long expirationMs;
    private final Clock clock;

    public JwtService(AppProperties properties, Clock clock) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.jwt().secret()));
        this.expirationMs = properties.jwt().expiration();
        this.clock = clock;
    }

    public String issue(User user) {
        long now = clock.millis();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(user.getId()))
                .claim(USERNAME_CLAIM, user.getUsername())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public long expirationMs() {
        return expirationMs;
    }

    /** Returns the caller for a valid, unexpired token; empty for anything else. */
    public Optional<AuthUser> verify(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(ISSUER)
                    .clock(() -> new Date(clock.millis()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new AuthUser(Long.valueOf(claims.getSubject()),
                    claims.get(USERNAME_CLAIM, String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
