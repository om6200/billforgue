package com.omp.billforgue.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "invoice_sequences",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_invoice_sequences_tenant_year",
                columnNames = {"tenant_id", "year"}))
public class InvoiceSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false)
    private int year;

    @Column(name = "last_value", nullable = false)
    private int lastValue;

    protected InvoiceSequence() {
    }

    public int nextValue() {
        lastValue++;
        return lastValue;
    }
}
