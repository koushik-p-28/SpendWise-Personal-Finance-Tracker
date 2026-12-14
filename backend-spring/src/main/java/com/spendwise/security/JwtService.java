package com.spendwise.security;

import com.spendwise.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * HS256 JWT operations.
 * sub = user id (as string).
 * Expiry = now + expirationHours (from jwt.expiration-hours).
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProperties jwtProperties;

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(
                jwtProperties.secret().getBytes(StandardCharsets.UTF_8));
    }

    /** Create a signed HS256 token with sub=userId and exp=now+24h. */
    public String generateToken(Long userId) {
        Instant now    = Instant.now();
        Instant expiry = now.plus(jwtProperties.expirationHours(), ChronoUnit.HOURS);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey())
                .compact();
    }

    /**
     * Validate the token and return the Claims, or null if invalid/expired.
     * Never throws — callers should treat null as "unauthenticated".
     */
    public Claims validateToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Extract user id from a validated token's Claims. */
    public Long extractUserId(Claims claims) {
        return Long.parseLong(claims.getSubject());
    }
}
