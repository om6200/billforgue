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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "plans")
public class Plan extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 10)
    private BillingInterval billingInterval;

    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Column(nullable = false, length = 3)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    @Column(name = "included_units", nullable = false)
    private long includedUnits;

    @Column(name = "overage_price_per_unit", nullable = false, precision = 12, scale = 4)
    private BigDecimal overagePricePerUnit;

    @Column(name = "trial_days", nullable = false)
    private int trialDays;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private boolean deleted;

    protected Plan() {
    }

    public Plan(
            Long tenantId,
            String name,
            String code,
            BillingInterval billingInterval,
            BigDecimal basePrice,
            String currency,
            long includedUnits,
            BigDecimal overagePricePerUnit,
            int trialDays,
            boolean active) {
        this.tenantId = tenantId;
        this.name = name;
        this.code = code;
        this.billingInterval = billingInterval;
        this.basePrice = basePrice;
        this.currency = currency;
        this.includedUnits = includedUnits;
        this.overagePricePerUnit = overagePricePerUnit;
        this.trialDays = trialDays;
        this.active = active;
    }

    public void update(
            String name,
            String code,
            BillingInterval billingInterval,
            BigDecimal basePrice,
            String currency,
            long includedUnits,
            BigDecimal overagePricePerUnit,
            int trialDays,
            boolean active) {
        this.name = name;
        this.code = code;
        this.billingInterval = billingInterval;
        this.basePrice = basePrice;
        this.currency = currency;
        this.includedUnits = includedUnits;
        this.overagePricePerUnit = overagePricePerUnit;
        this.trialDays = trialDays;
        this.active = active;
    }

    public void softDelete() {
        this.deleted = true;
    }

    public Long getId() {
        return id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public BillingInterval getBillingInterval() {
        return billingInterval;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public String getCurrency() {
        return currency;
    }

    public long getIncludedUnits() {
        return includedUnits;
    }

    public BigDecimal getOveragePricePerUnit() {
        return overagePricePerUnit;
    }

    public int getTrialDays() {
        return trialDays;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isDeleted() {
        return deleted;
    }
}
