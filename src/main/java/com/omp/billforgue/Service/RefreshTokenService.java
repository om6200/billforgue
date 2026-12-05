package com.omp.billforgue.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.UnauthorizedException;
import com.omp.billforgue.Dto.AccessToken;
import com.omp.billforgue.Dto.TokenResponse;
import com.omp.billforgue.Entity.RefreshToken;
import com.omp.billforgue.Entity.TenantStatus;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.RefreshTokenRepository;

@Service
public class RefreshTokenService {

    private static final String INVALID_REFRESH_TOKEN = "Invalid refresh token";
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final long refreshTtlDays;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            @Value("${app.jwt.refresh-ttl-days}") long refreshTtlDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.refreshTtlDays = refreshTtlDays;
    }

    @Transactional
    public String create(User user) {
        String rawToken = generateRawToken();
        saveToken(user, rawToken);
        return rawToken;
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse rotate(String rawToken) {
        RefreshToken current = findToken(rawToken);
        if (current.isRevoked()) {
            revokeAllForUser(current.getUser());
            throw invalidRefreshToken();
        }

        if (isExpired(current)) {
            throw invalidRefreshToken();
        }

        User user = current.getUser();
        if (!isActiveUser(user)) {
            current.revoke();
            throw invalidRefreshToken();
        }

        current.revoke();
        return createTokenResponse(user);
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken))
                .filter(token -> !token.isRevoked())
                .ifPresent(token -> token.revoke());
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void saveToken(User user, String rawToken) {
        Instant expiresAt = Instant.now().plus(refreshTtlDays, ChronoUnit.DAYS);
        refreshTokenRepository.save(new RefreshToken(user, hash(rawToken), expiresAt));
    }

    private RefreshToken findToken(String rawToken) {
        return refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(this::invalidRefreshToken);
    }

    private boolean isExpired(RefreshToken token) {
        return !token.getExpiresAt().isAfter(Instant.now());
    }

    private boolean isActiveUser(User user) {
        return user.isEnabled() && user.getTenant().getStatus() == TenantStatus.ACTIVE;
    }

    private void revokeAllForUser(User user) {
        refreshTokenRepository.revokeAllByUserId(user.getId());
    }

    private TokenResponse createTokenResponse(User user) {
        String refreshToken = generateRawToken();
        saveToken(user, refreshToken);
        AccessToken accessToken = jwtService.createAccessToken(user);

        return new TokenResponse(
                accessToken.value(),
                refreshToken,
                "Bearer",
                accessToken.expiresInSeconds());
    }

    private UnauthorizedException invalidRefreshToken() {
        return new UnauthorizedException(INVALID_REFRESH_TOKEN);
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
