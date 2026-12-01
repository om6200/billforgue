package com.omp.billforgue.Dto;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds) {
}
