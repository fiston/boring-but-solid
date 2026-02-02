package com.boringbutsolid.chat.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret",
                "test-secret-key-must-be-at-least-32-characters-long-for-testing");
        ReflectionTestUtils.setField(tokenProvider, "accessTokenExpirationMs", 600000L);
        ReflectionTestUtils.setField(tokenProvider, "refreshTokenExpirationMs", 604800000L);
        tokenProvider.init();
    }

    @Test
    @DisplayName("Should generate valid access token")
    void shouldGenerateValidAccessToken() {
        UUID userId = UUID.randomUUID();
        String username = "testuser";
        String role = "USER";

        String token = tokenProvider.generateAccessToken(userId, username, role);

        assertThat(token).isNotEmpty();
        assertThat(tokenProvider.validateToken(token)).isTrue();
        assertThat(tokenProvider.getUserIdFromToken(token)).isEqualTo(userId);
        assertThat(tokenProvider.getUsernameFromToken(token)).isEqualTo(username);
        assertThat(tokenProvider.getRoleFromToken(token)).isEqualTo(role);
    }

    @Test
    @DisplayName("Should reject invalid token")
    void shouldRejectInvalidToken() {
        assertThat(tokenProvider.validateToken("invalid-token")).isFalse();
        assertThat(tokenProvider.validateToken("")).isFalse();
        assertThat(tokenProvider.validateToken(null)).isFalse();
    }

    @Test
    @DisplayName("Should generate unique refresh token values")
    void shouldGenerateUniqueRefreshTokenValues() {
        String token1 = tokenProvider.generateRefreshTokenValue();
        String token2 = tokenProvider.generateRefreshTokenValue();

        assertThat(token1).isNotEmpty();
        assertThat(token2).isNotEmpty();
        assertThat(token1).isNotEqualTo(token2);
    }

    @Test
    @DisplayName("Should reject modified token")
    void shouldRejectModifiedToken() {
        UUID userId = UUID.randomUUID();
        String token = tokenProvider.generateAccessToken(userId, "testuser", "USER");

        // Modify the token
        String modifiedToken = token.substring(0, token.length() - 5) + "xxxxx";

        assertThat(tokenProvider.validateToken(modifiedToken)).isFalse();
    }
}
