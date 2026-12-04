package com.talentFlow.auth.infrastructure.security;

import com.talentFlow.auth.domain.RevokedToken;
import com.talentFlow.auth.infrastructure.repository.RevokedTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Per-token revocation (denylist) for access tokens. Revoking every token of a user at once is done
 * by bumping {@link com.talentFlow.auth.domain.User#revokeAllTokens()} instead.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenRevocationService {

    private final RevokedTokenRepository revokedTokenRepository;
    private final MongoTemplate mongoTemplate;
    private final JwtService jwtService;

    /** Mongo auto-index creation is off, so make sure the TTL index that purges expired entries exists. */
    @PostConstruct
    void ensureTtlIndex() {
        try {
            mongoTemplate.indexOps(RevokedToken.class)
                    .ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(Duration.ZERO));
        } catch (RuntimeException exception) {
            log.warn("Could not create TTL index on revoked_tokens.expiresAt; expired entries will not be purged", exception);
        }
    }

    /**
     * Revokes a single access token until it expires. Invalid or already-expired tokens are ignored,
     * since they are rejected anyway.
     */
    public void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        Claims claims;
        try {
            claims = jwtService.parseClaims(token);
        } catch (JwtException | IllegalArgumentException exception) {
            return;
        }
        revokedTokenRepository.save(new RevokedToken(revocationKey(token, claims), claims.getExpiration()));
    }

    public boolean isRevoked(String token, Claims claims) {
        return revokedTokenRepository.existsById(revocationKey(token, claims));
    }

    static String revocationKey(String token, Claims claims) {
        String jti = claims.getId();
        if (jti != null && !jti.isBlank()) {
            return jti;
        }
        return "sha256:" + sha256(token);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }
}
