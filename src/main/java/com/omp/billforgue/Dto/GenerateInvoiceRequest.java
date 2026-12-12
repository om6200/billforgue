package com.omp.billforgue.Dto;

import jakarta.validation.constraints.NotNull;

public record GenerateInvoiceRequest(@NotNull Long subscriptionId) {
}
