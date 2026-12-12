package com.omp.billforgue.Entity;

import java.math.BigDecimal;

import com.omp.billforgue.Common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "payments")
public class Payment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    protected Payment() {
    }

    public Payment(
            Long tenantId,
            Long invoiceId,
            BigDecimal amount,
            PaymentStatus status,
            String failureReason) {
        this.tenantId = tenantId;
        this.invoiceId = invoiceId;
        this.amount = amount;
        this.status = status;
        this.failureReason = failureReason;
    }

    public Long getId() {
        return id;
    }
}
