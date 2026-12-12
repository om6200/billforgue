package com.omp.billforgue.Dto;

import java.time.Instant;

import com.omp.billforgue.Entity.Customer;

public record CustomerResponse(
        Long id,
        String name,
        String email,
        String phone,
        Instant createdAt) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getCreatedAt());
    }
}
