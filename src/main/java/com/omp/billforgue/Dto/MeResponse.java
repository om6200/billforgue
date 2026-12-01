package com.omp.billforgue.Dto;

public record MeResponse(
        Long id,
        String email,
        String role,
        Long tenantId) {
}
