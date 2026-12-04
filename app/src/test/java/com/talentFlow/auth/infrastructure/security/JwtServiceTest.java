package com.talentFlow.auth.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    static final String SECRET = "test-secret-that-is-definitely-at-least-32-bytes";

    private final JwtService jwtService = new JwtService(SECRET, 120);

    static UserPrincipal principal(String email, int tokenVersion) {
        return new UserPrincipal(UUID.randomUUID(), UUID.randomUUID(), email, "hash", true, true, tokenVersion,
                List.of(new SimpleGrantedAuthority("ROLE_LEARNER")));
    }

    @Test
    void issuedTokensCarryUniqueJtiIssuedAtAndVersion() {
        String first = jwtService.generateToken("user@test.local", null, 3);
        String second = jwtService.generateToken("user@test.local", null, 3);

        Claims claims = jwtService.parseClaims(first);
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(jwtService.extractTokenVersion(claims)).isEqualTo(3);
        assertThat(jwtService.parseClaims(second).getId()).isNotEqualTo(claims.getId());
    }

    @Test
    void tokenIsValidForMatchingUserAndVersion() {
        String token = jwtService.generateToken("user@test.local", null, 2);

        assertThat(jwtService.isTokenValid(token, principal("user@test.local", 2))).isTrue();
    }

    @Test
    void tokenIsRejectedAfterTokenVersionChanges() {
        String token = jwtService.generateToken("user@test.local", null, 0);

        assertThat(jwtService.isTokenValid(token, principal("user@test.local", 1))).isFalse();
    }

    @Test
    void tokenIsRejectedForAnotherUser() {
        String token = jwtService.generateToken("user@test.local", null, 0);

        assertThat(jwtService.isTokenValid(token, principal("other@test.local", 0))).isFalse();
    }

    @Test
    void legacyTokenWithoutVersionClaimIsTreatedAsVersionZero() {
        String legacy = Jwts.builder()
                .subject("user@test.local")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(jwtService.isTokenValid(legacy, principal("user@test.local", 0))).isTrue();
        assertThat(jwtService.isTokenValid(legacy, principal("user@test.local", 1))).isFalse();
    }

    @Test
    void expiredTokenFailsToParse() {
        String expired = Jwts.builder()
                .subject("user@test.local")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwtService.parseClaims(expired)).isInstanceOf(ExpiredJwtException.class);
    }
}
