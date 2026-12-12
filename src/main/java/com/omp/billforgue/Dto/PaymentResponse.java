package com.omp.billforgue.Dto;

import java.math.BigDecimal;

import com.omp.billforgue.Entity.InvoiceStatus;
import com.omp.billforgue.Entity.PaymentStatus;
import com.omp.billforgue.Entity.SubscriptionStatus;

public record PaymentResponse(
        Long paymentId,
        Long invoiceId,
        BigDecimal amount,
        PaymentStatus paymentStatus,
        InvoiceStatus invoiceStatus,
        SubscriptionStatus subscriptionStatus) {
}
