package com.omp.billforgue.Dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceStatus;

public record InvoiceSummaryResponse(
        Long id,
        String number,
        Long customerId,
        String customerName,
        Long subscriptionId,
        Instant periodStart,
        Instant periodEnd,
        String currency,
        BigDecimal total,
        InvoiceStatus status,
        Instant dueDate) {

    public static InvoiceSummaryResponse from(Invoice invoice) {
        return new InvoiceSummaryResponse(
                invoice.getId(),
                invoice.getNumber(),
                invoice.getCustomer().getId(),
                invoice.getCustomer().getName(),
                invoice.getSubscriptionId(),
                invoice.getPeriodStart(),
                invoice.getPeriodEnd(),
                invoice.getCurrency(),
                invoice.getTotal(),
                invoice.getStatus(),
                invoice.getDueDate());
    }
}
