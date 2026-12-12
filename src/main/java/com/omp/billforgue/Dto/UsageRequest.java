package com.omp.billforgue.Dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record UsageRequest(
        @NotNull Long subscriptionId,
        @NotBlank @Size(max = 50) String metric,
        @NotNull @Positive Long quantity,
        Instant eventTime) {
}
