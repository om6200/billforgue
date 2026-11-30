package com.omp.billforgue.Dto;

import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;

public record RegisterTenantResponse(
        Long tenantId,
        String tenantName,
        String slug,
        String adminEmail) {

    public static RegisterTenantResponse from(Tenant tenant, User admin) {
        return new RegisterTenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getSlug(),
                admin.getEmail());
    }
}