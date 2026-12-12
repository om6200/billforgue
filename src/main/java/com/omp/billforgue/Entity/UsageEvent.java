package com.omp.billforgue.Entity;

import java.time.Instant;

import com.omp.billforgue.Common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usage_events")
public class UsageEvent extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(nullable = false, length = 50)
    private String metric;

    @Column(nullable = false)
    private Long quantity;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    protected UsageEvent() {
    }

    public UsageEvent(
            Long tenantId,
            Long subscriptionId,
            String metric,
            Long quantity,
            Instant eventTime,
            String idempotencyKey) {
        this.tenantId = tenantId;
        this.subscriptionId = subscriptionId;
        this.metric = metric;
        this.quantity = quantity;
        this.eventTime = eventTime;
        this.idempotencyKey = idempotencyKey;
    }

    public boolean hasSameData(
            Long subscriptionId,
            String metric,
            Long quantity,
            Instant eventTime) {
        return this.subscriptionId.equals(subscriptionId)
                && this.metric.equals(metric)
                && this.quantity.equals(quantity)
                && (eventTime == null || this.eventTime.equals(eventTime));
    }

    public Long getId() {
        return id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Long getSubscriptionId() {
        return subscriptionId;
    }

    public String getMetric() {
        return metric;
    }

    public Long getQuantity() {
        return quantity;
    }

    public Instant getEventTime() {
        return eventTime;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
