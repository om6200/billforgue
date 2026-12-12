package com.omp.billforgue.Dto;

import jakarta.validation.constraints.NotNull;

public record SubscriptionRequest(
        @NotNull Long customerId,
        @NotNull Long planId) {
}
