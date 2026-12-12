package com.omp.billforgue.Dto;

import java.math.BigDecimal;

import com.omp.billforgue.Entity.InvoiceLineItem;

public record InvoiceLineItemResponse(
        String description,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal amount) {

    public static InvoiceLineItemResponse from(InvoiceLineItem lineItem) {
        return new InvoiceLineItemResponse(
                lineItem.getDescription(),
                lineItem.getQuantity(),
                lineItem.getUnitPrice(),
                lineItem.getAmount());
    }
}
