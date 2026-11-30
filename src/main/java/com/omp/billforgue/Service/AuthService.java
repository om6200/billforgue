package com.omp.billforgue.Service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Dto.RegisterTenantRequest;
import com.omp.billforgue.Dto.RegisterTenantResponse;

@Service
public class AuthService {

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

     @Autowired
    private PasswordEncoder passwordEncoder;
  


    @Transactional
    public RegisterTenantResponse registerTenant(RegisterTenantRequest request) {
        String companyName = request.companyName().trim();
        String email = request.email().trim().toLowerCase();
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

    private String toSlug(String name) {
        String slug = name.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")   // anything else becomes a hyphen
                .replaceAll("^-+|-+$", "");      // trim leading/trailing hyphens
        return slug.isEmpty() ? "tenant" : slug;
    }
}