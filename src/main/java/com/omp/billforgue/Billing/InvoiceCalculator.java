package com.omp.billforgue.Billing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class InvoiceCalculator {

    private static final int MONEY_SCALE = 2;
    private static final int UNIT_PRICE_SCALE = 4;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ISO_LOCAL_DATE;

    public Calculation calculate(
            String planName,
            Instant periodStart,
            Instant periodEnd,
            BigDecimal basePrice,
            long includedUnits,
            BigDecimal overagePricePerUnit,
            long totalUsage,
            BigDecimal taxRate) {
        BigDecimal baseAmount = money(basePrice);
        List<CalculatedLineItem> lineItems = new ArrayList<>();
        lineItems.add(new CalculatedLineItem(
                planDescription(planName, periodStart, periodEnd),
                BigDecimal.ONE.setScale(MONEY_SCALE),
                basePrice.setScale(UNIT_PRICE_SCALE, RoundingMode.HALF_UP),
                baseAmount));

        long overageUnits = Math.max(0, totalUsage - includedUnits);
        if (overageUnits > 0) {
            BigDecimal overageQuantity = BigDecimal.valueOf(overageUnits);
            BigDecimal overageAmount = money(
                    overageQuantity.multiply(overagePricePerUnit));
            lineItems.add(new CalculatedLineItem(
                    "Usage overage",
                    overageQuantity.setScale(MONEY_SCALE),
                    overagePricePerUnit.setScale(UNIT_PRICE_SCALE, RoundingMode.HALF_UP),
                    overageAmount));
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(MONEY_SCALE);
        for (CalculatedLineItem lineItem : lineItems) {
            subtotal = subtotal.add(lineItem.amount());
        }
        BigDecimal tax = money(subtotal.multiply(taxRate).movePointLeft(2));
        BigDecimal total = money(subtotal.add(tax));

        return new Calculation(List.copyOf(lineItems), subtotal, tax, total);
    }

    private String planDescription(String planName, Instant start, Instant end) {
        LocalDate startDate = start.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate endDate = end.atZone(ZoneOffset.UTC).toLocalDate();
        return planName + ", " + DATE_FORMAT.format(startDate)
                + " to " + DATE_FORMAT.format(endDate);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public record CalculatedLineItem(
            String description,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount) {
    }

    public record Calculation(
            List<CalculatedLineItem> lineItems,
            BigDecimal subtotal,
            BigDecimal tax,
            BigDecimal total) {
    }
}
