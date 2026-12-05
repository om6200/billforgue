package com.omp.billforgue.Service;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.InvalidCredentialsException;
import com.omp.billforgue.Dto.AccessToken;
import com.omp.billforgue.Dto.RegisterTenantRequest;
import com.omp.billforgue.Dto.RegisterTenantResponse;
import com.omp.billforgue.Dto.TokenResponse;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.TenantStatus;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;

@Service
public class AuthService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(TenantRepository tenantRepository,
                       UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       RefreshTokenService refreshTokenService) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public RegisterTenantResponse registerTenant(RegisterTenantRequest request) {
        String companyName = request.companyName().trim();
        String email = normalizeEmail(request.email());
        String slug = toSlug(companyName);

        if (tenantRepository.existsBySlug(slug)) {
            throw new ConflictException("A company with this name already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }

        Tenant tenant = tenantRepository.save(new Tenant(companyName, slug, email));

        User admin = userRepository.save(new User(
                tenant,
                email,
                passwordEncoder.encode(request.password()),
                Role.TENANT_ADMIN));

        return RegisterTenantResponse.from(tenant, admin);
    }

    @Transactional
    public TokenResponse login(String email, String password) {
        User user = userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(InvalidCredentialsException::new);

        if (!user.isEnabled()
                || user.getTenant().getStatus() != TenantStatus.ACTIVE
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        String refreshToken = refreshTokenService.create(user);
        AccessToken accessToken = jwtService.createAccessToken(user);

        return new TokenResponse(
                accessToken.value(),
                refreshToken,
                "Bearer",
                accessToken.expiresInSeconds());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String toSlug(String name) {
        String slug = name.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")   // anything else becomes a hyphen
                .replaceAll("^-+|-+$", "");      // trim leading/trailing hyphens
        return slug.isEmpty() ? "tenant" : slug;
    }
}