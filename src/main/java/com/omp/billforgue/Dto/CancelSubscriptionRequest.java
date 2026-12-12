package com.omp.billforgue.Dto;

import jakarta.validation.constraints.NotNull;

public record CancelSubscriptionRequest(@NotNull Boolean atPeriodEnd) {
}
