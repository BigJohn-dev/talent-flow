package com.talentFlow.auth.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    static final String ORG_ID_CLAIM = "orgId";
    static final String TOKEN_VERSION_CLAIM = "ver";

    private final SecretKey signingKey;
    private final long expirationSeconds;

    public JwtService(
            @Value("${app.security.jwt-secret}") String jwtSecret,
            @Value("${app.security.jwt-expiration-minutes:120}") long jwtExpirationMinutes
    ) {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.security.jwt-secret must be at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationSeconds = jwtExpirationMinutes * 60;
    }

    public String generateToken(UserDetails userDetails) {
        int tokenVersion = userDetails instanceof UserPrincipal principal ? principal.getTokenVersion() : 0;
        return generateToken(userDetails.getUsername(), null, tokenVersion);
    }

    public String generateToken(String subject) {
        return generateToken(subject, null, 0);
    }

    public String generateToken(String subject, UUID organizationId) {
        return generateToken(subject, organizationId, 0);
    }

    /**
     * Issues a signed access token carrying a unique {@code jti} (used for per-token revocation on logout)
     * and the user's current token version (used to revoke every token of a user at once).
     */
    public String generateToken(String subject, UUID organizationId, int tokenVersion) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(expirationSeconds);
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(TOKEN_VERSION_CLAIM, tokenVersion)
                .signWith(signingKey);
        if (organizationId != null) {
            builder.claim(ORG_ID_CLAIM, organizationId.toString());
        }
        return builder.compact();
    }

    /**
     * Verifies the signature and expiry and returns the claims.
     *
     * @throws io.jsonwebtoken.JwtException if the token is malformed, tampered with or expired
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractOrganizationId(String token) {
        Object orgId = parseClaims(token).get(ORG_ID_CLAIM);
        return orgId == null ? null : orgId.toString();
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    /** Tokens issued before versioning existed carry no {@code ver} claim and are treated as version 0. */
    public int extractTokenVersion(Claims claims) {
        Object version = claims.get(TOKEN_VERSION_CLAIM);
        return version instanceof Number number ? number.intValue() : 0;
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        return isTokenValid(parseClaims(token), userDetails);
    }

    /**
     * A token is valid for a user when it belongs to them, has not expired, and was issued
     * at the user's current token version.
     */
    public boolean isTokenValid(Claims claims, UserDetails userDetails) {
        if (!userDetails.getUsername().equals(claims.getSubject())) {
            return false;
        }
        if (claims.getExpiration() == null || claims.getExpiration().before(new Date())) {
            return false;
        }
        int currentVersion = userDetails instanceof UserPrincipal principal ? principal.getTokenVersion() : 0;
        return extractTokenVersion(claims) == currentVersion;
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }
}
