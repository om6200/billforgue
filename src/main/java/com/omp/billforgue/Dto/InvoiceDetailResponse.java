package com.omp.billforgue.Dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceStatus;

public record InvoiceDetailResponse(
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
        Instant dueDate,
        BigDecimal subtotal,
        BigDecimal taxRate,
        BigDecimal tax,
        Long version,
        List<InvoiceLineItemResponse> lineItems) {

    public static InvoiceDetailResponse from(Invoice invoice) {
        List<InvoiceLineItemResponse> lineItems = invoice.getLineItems().stream()
                .map(InvoiceLineItemResponse::from)
                .toList();
        return new InvoiceDetailResponse(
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
                invoice.getDueDate(),
                invoice.getSubtotal(),
                invoice.getTaxRate(),
                invoice.getTax(),
                invoice.getVersion(),
                lineItems);
    }
}
