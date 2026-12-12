package com.omp.billforgue.Dto;

import java.time.Instant;

import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;

public record SubscriptionResponse(
        Long id,
        Long customerId,
        String customerName,
        Long planId,
        String planName,
        Long nextPlanId,
        String nextPlanName,
        SubscriptionStatus status,
        Instant trialEnd,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        boolean cancelAtPeriodEnd,
        Instant cancelledAt,
        Long version) {

    public static SubscriptionResponse from(Subscription subscription) {
        return from(subscription, null);
    }

    public static SubscriptionResponse from(Subscription subscription, String nextPlanName) {
        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getCustomer().getId(),
                subscription.getCustomer().getName(),
                subscription.getPlan().getId(),
                subscription.getPlan().getName(),
                subscription.getNextPlanId(),
                nextPlanName,
                subscription.getStatus(),
                subscription.getTrialEnd(),
                subscription.getCurrentPeriodStart(),
                subscription.getCurrentPeriodEnd(),
                subscription.isCancelAtPeriodEnd(),
                subscription.getCancelledAt(),
                subscription.getVersion());
    }
}
