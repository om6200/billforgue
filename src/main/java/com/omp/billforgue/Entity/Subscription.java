package com.omp.billforgue.Entity;

import java.time.Instant;

import com.omp.billforgue.Common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "subscriptions")
public class Subscription extends BaseEntity {

    private static final SubscriptionStateMachine STATE_MACHINE = new SubscriptionStateMachine();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private Plan plan;

    @Column(name = "next_plan_id")
    private Long nextPlanId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "trial_end")
    private Instant trialEnd;

    @Column(name = "current_period_start", nullable = false)
    private Instant currentPeriodStart;

    @Column(name = "current_period_end", nullable = false)
    private Instant currentPeriodEnd;

    @Column(name = "cancel_at_period_end", nullable = false)
    private boolean cancelAtPeriodEnd;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected Subscription() {
    }

    public Subscription(
            Long tenantId,
            Customer customer,
            Plan plan,
            SubscriptionStatus status,
            Instant trialEnd,
            Instant currentPeriodStart,
            Instant currentPeriodEnd) {
        this.tenantId = tenantId;
        this.customer = customer;
        this.plan = plan;
        this.status = status;
        this.trialEnd = trialEnd;
        this.currentPeriodStart = currentPeriodStart;
        this.currentPeriodEnd = currentPeriodEnd;
    }

    public void transitionTo(SubscriptionStatus next) {
        STATE_MACHINE.assertTransition(status, next);
        status = next;
    }

    public void scheduleCancellation() {
        cancelAtPeriodEnd = true;
    }

    public void cancelImmediately(Instant cancelledAt) {
        transitionTo(SubscriptionStatus.CANCELLED);
        this.cancelledAt = cancelledAt;
        cancelAtPeriodEnd = false;
    }

    public void schedulePlanChange(Long nextPlanId) {
        this.nextPlanId = nextPlanId;
    }

    public void changePlan(Plan plan) {
        this.plan = plan;
    }

    public void clearNextPlan() {
        nextPlanId = null;
    }

    public void updatePeriod(Instant periodStart, Instant periodEnd) {
        currentPeriodStart = periodStart;
        currentPeriodEnd = periodEnd;
    }

    public Long getId() {
        return id;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Plan getPlan() {
        return plan;
    }

    public Long getNextPlanId() {
        return nextPlanId;
    }

    public SubscriptionStatus getStatus() {
        return status;
    }

    public Instant getTrialEnd() {
        return trialEnd;
    }

    public Instant getCurrentPeriodStart() {
        return currentPeriodStart;
    }

    public Instant getCurrentPeriodEnd() {
        return currentPeriodEnd;
    }

    public boolean isCancelAtPeriodEnd() {
        return cancelAtPeriodEnd;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public Long getVersion() {
        return super.getVersion();
    }
}
