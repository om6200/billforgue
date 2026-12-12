package com.omp.billforgue.Dto;

import java.time.Instant;

import com.omp.billforgue.Entity.UsageEvent;

public record UsageEventResponse(
        Long id,
        Long subscriptionId,
        String metric,
        Long quantity,
        Instant eventTime) {

    public static UsageEventResponse from(UsageEvent event) {
        return new UsageEventResponse(
                event.getId(),
                event.getSubscriptionId(),
                event.getMetric(),
                event.getQuantity(),
                event.getEventTime());
    }
}
