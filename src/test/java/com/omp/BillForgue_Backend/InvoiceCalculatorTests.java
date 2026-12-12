package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.omp.billforgue.Billing.InvoiceCalculator;
import com.omp.billforgue.Billing.InvoiceCalculator.Calculation;

class InvoiceCalculatorTests {

    private final InvoiceCalculator calculator = new InvoiceCalculator();
    private final Instant periodStart = Instant.parse("2026-12-01T00:00:00Z");
    private final Instant periodEnd = Instant.parse("2027-01-01T00:00:00Z");

    @Test
    void calculatesBaseOverageAndTaxWithHalfUpRounding() {
        Calculation result = calculator.calculate(
                "Starter",
                periodStart,
                periodEnd,
                new BigDecimal("499.00"),
                1000,
                new BigDecimal("0.5555"),
                1002,
                new BigDecimal("18.00"));

        assertEquals(new BigDecimal("500.11"), result.subtotal());
        assertEquals(new BigDecimal("90.02"), result.tax());
        assertEquals(new BigDecimal("590.13"), result.total());
        assertEquals(2, result.lineItems().size());
        assertEquals("Starter, 2026-12-01 to 2027-01-01",
                result.lineItems().get(0).description());
        assertEquals(new BigDecimal("1.11"), result.lineItems().get(1).amount());
    }

    @Test
    void doesNotAddOverageWhenUsageIsWithinIncludedUnits() {
        Calculation result = calculator.calculate(
                "Starter",
                periodStart,
                periodEnd,
                new BigDecimal("100.00"),
                1000,
                new BigDecimal("0.50"),
                900,
                BigDecimal.ZERO);

        assertEquals(1, result.lineItems().size());
        assertEquals(new BigDecimal("100.00"), result.subtotal());
        assertEquals(new BigDecimal("0.00"), result.tax());
        assertEquals(new BigDecimal("100.00"), result.total());
    }
}
