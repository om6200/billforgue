package com.omp.billforgue.Dto;

import java.math.BigDecimal;

import com.omp.billforgue.Entity.BillingInterval;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record PlanRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 50) String code,
        @NotNull BillingInterval billingInterval,
        @NotNull @DecimalMin("0.00") BigDecimal basePrice,
        @NotBlank @Size(min = 3, max = 3) @Pattern(regexp = "[A-Za-z]{3}") String currency,
        @PositiveOrZero long includedUnits,
        @NotNull @DecimalMin("0.00") BigDecimal overagePricePerUnit,
        @PositiveOrZero int trialDays,
        boolean active) {
}
