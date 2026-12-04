package com.talentFlow.auth.infrastructure.security;

import com.talentFlow.auth.domain.RevokedToken;
import com.talentFlow.auth.infrastructure.repository.RevokedTokenRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenRevocationServiceTest {

    private final JwtService jwtService = new JwtService(JwtServiceTest.SECRET, 120);
    private final RevokedTokenRepository repository = mock(RevokedTokenRepository.class);
    private final TokenRevocationService service =
            new TokenRevocationService(repository, mock(MongoTemplate.class), jwtService);

    @Test
    void revokeStoresJtiUntilTokenExpiry() {
        String token = jwtService.generateToken("user@test.local", null, 0);
        Claims claims = jwtService.parseClaims(token);

        service.revoke(token);

        ArgumentCaptor<RevokedToken> captor = ArgumentCaptor.forClass(RevokedToken.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(claims.getId());
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(claims.getExpiration());
    }

    @Test
    void revokeIgnoresMissingOrInvalidTokens() {
        service.revoke(null);
        service.revoke("   ");
        service.revoke("not-a-jwt");

        verify(repository, never()).save(any());
    }

    @Test
    void isRevokedLooksUpTheTokensJti() {
        String token = jwtService.generateToken("user@test.local", null, 0);
        Claims claims = jwtService.parseClaims(token);
        when(repository.existsById(claims.getId())).thenReturn(true);

        assertThat(service.isRevoked(token, claims)).isTrue();
    }
}
