package com.omp.billforgue.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import com.omp.billforgue.Dto.TokenResponse;
import com.omp.billforgue.Entity.User;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final long accessTtlMinutes;

    public JwtService(
            JwtEncoder jwtEncoder,
            @Value("${app.jwt.access-ttl-minutes}") long accessTtlMinutes) {
        this.jwtEncoder = jwtEncoder;
        this.accessTtlMinutes = accessTtlMinutes;
    }

    public TokenResponse createAccessToken(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(accessTtlMinutes, ChronoUnit.MINUTES);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("tenantId", user.getTenant().getId())
                .claim("role", user.getRole().name())
                .claim("email", user.getEmail())
                .build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        return new TokenResponse(token, "Bearer", ChronoUnit.SECONDS.between(issuedAt, expiresAt));
    }
}
