package com.omp.billforgue.Dto;

import jakarta.validation.constraints.NotNull;

public record ChangeSubscriptionPlanRequest(@NotNull Long newPlanId) {
}
