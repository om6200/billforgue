package com.omp.billforgue.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Plan;

public record PlanResponse(
        Long id,
        Long tenantId,
        String name,
        String code,
        BillingInterval billingInterval,
        BigDecimal basePrice,
        String currency,
        long includedUnits,
        BigDecimal overagePricePerUnit,
        int trialDays,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        Long version) {

    public static PlanResponse from(Plan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getTenantId(),
                plan.getName(),
                plan.getCode(),
                plan.getBillingInterval(),
                plan.getBasePrice(),
                plan.getCurrency(),
                plan.getIncludedUnits(),
                plan.getOveragePricePerUnit(),
                plan.getTrialDays(),
                plan.isActive(),
                plan.getCreatedAt(),
                plan.getUpdatedAt(),
                plan.getVersion());
    }
}
