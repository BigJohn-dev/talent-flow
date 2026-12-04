package com.talentFlow.auth.infrastructure.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private static final String EMAIL = "user@test.local";

    private final JwtService jwtService = new JwtService(JwtServiceTest.SECRET, 120);
    private final CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
    private final TokenRevocationService revocationService = mock(TokenRevocationService.class);
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtService, userDetailsService, revocationService);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private boolean authenticates(String token) throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication() != null;
    }

    @Test
    void validTokenAuthenticates() throws Exception {
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(JwtServiceTest.principal(EMAIL, 0));
        when(revocationService.isRevoked(anyString(), any(Claims.class))).thenReturn(false);

        assertThat(authenticates(jwtService.generateToken(EMAIL, null, 0))).isTrue();
    }

    @Test
    void revokedTokenIsRejectedImmediately() throws Exception {
        String token = jwtService.generateToken(EMAIL, null, 0);
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(JwtServiceTest.principal(EMAIL, 0));
        when(revocationService.isRevoked(anyString(), any(Claims.class))).thenReturn(false);
        assertThat(authenticates(token)).isTrue();

        // e.g. after POST /api/v1/auth/logout
        when(revocationService.isRevoked(anyString(), any(Claims.class))).thenReturn(true);

        assertThat(authenticates(token)).isFalse();
    }

    @Test
    void tokenIssuedBeforeUserWideRevocationIsRejected() throws Exception {
        String token = jwtService.generateToken(EMAIL, null, 0);
        // e.g. after a password reset or admin deactivation bumped the user's token version
        when(userDetailsService.loadUserByUsername(EMAIL)).thenReturn(JwtServiceTest.principal(EMAIL, 1));
        when(revocationService.isRevoked(anyString(), any(Claims.class))).thenReturn(false);

        assertThat(authenticates(token)).isFalse();
    }

    @Test
    void malformedTokenIsIgnored() throws Exception {
        assertThat(authenticates("garbage")).isFalse();
    }
}
