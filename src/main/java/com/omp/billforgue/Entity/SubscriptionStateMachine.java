package com.omp.billforgue.Entity;

import java.util.Map;
import java.util.Set;

import com.omp.billforgue.Common.IllegalStateTransitionException;

public class SubscriptionStateMachine {

    private static final Map<SubscriptionStatus, Set<SubscriptionStatus>> ALLOWED_TRANSITIONS =
            Map.of(
                    SubscriptionStatus.TRIAL,
                    Set.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELLED),
                    SubscriptionStatus.ACTIVE,
                    Set.of(SubscriptionStatus.PAST_DUE, SubscriptionStatus.CANCELLED),
                    SubscriptionStatus.PAST_DUE,
                    Set.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELLED),
                    SubscriptionStatus.CANCELLED,
                    Set.of());

    public boolean canTransition(SubscriptionStatus from, SubscriptionStatus to) {
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void assertTransition(SubscriptionStatus from, SubscriptionStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateTransitionException(
                    "Subscription cannot transition from " + from + " to " + to);
        }
    }
}
