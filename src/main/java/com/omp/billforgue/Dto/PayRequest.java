package com.omp.billforgue.Dto;

import com.omp.billforgue.Entity.PaymentSimulation;

import jakarta.validation.constraints.NotNull;

public record PayRequest(@NotNull PaymentSimulation simulate) {
}
