package com.omp.billforgue.Dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterTenantRequest(

        @NotBlank(message = "must not be blank")
        @Size(max = 150, message = "must be at most 150 characters")
        String companyName,

        @NotBlank(message = "must not be blank")
        @Email(message = "must be a valid email address")
        @Size(max = 255, message = "must be at most 255 characters")
        String email,

        @NotBlank(message = "must not be blank")
        @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
        String password) {

    // A record's default toString() prints every field, which would put the
    // plain-text password into logs. Mask it.
    @Override
    public String toString() {
        return "RegisterTenantRequest[companyName=" + companyName
                + ", email=" + email + ", password=****]";
    }
}