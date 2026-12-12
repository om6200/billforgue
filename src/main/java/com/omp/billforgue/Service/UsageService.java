package com.omp.billforgue.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Common.TenantContext;
import com.omp.billforgue.Common.UsageValidationException;
import com.omp.billforgue.Dto.UsageEventResponse;
import com.omp.billforgue.Dto.UsageRequest;
import com.omp.billforgue.Dto.UsageResult;
import com.omp.billforgue.Dto.UsageSummaryItem;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Entity.UsageEvent;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.UsageEventRepository;

@Service
public class UsageService {

    private static final long FUTURE_TOLERANCE_SECONDS = 5 * 60;
    private static final String IDEMPOTENCY_CONFLICT =
            "Idempotency key was already used with different data";

    private final UsageEventRepository usageEventRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final Clock clock;

    public UsageService(
            UsageEventRepository usageEventRepository,
            SubscriptionRepository subscriptionRepository,
            Clock clock) {
        this.usageEventRepository = usageEventRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.clock = clock;
    }
    public UsageResult record(String idempotencyKey, UsageRequest request) {
        validateIdempotencyKey(idempotencyKey);
        Long tenantId = TenantContext.get();
        Subscription subscription = findSubscription(request.subscriptionId(), tenantId);

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ConflictException("Cannot record usage for a cancelled subscription");
        }

        Instant now = Instant.now(clock);
        Instant eventTime = (request.eventTime() == null ? now : request.eventTime())
                .truncatedTo(ChronoUnit.MICROS);
        Instant eventTimeToMatch = request.eventTime() == null ? null : eventTime;
        validateEventTime(eventTime, subscription.getCurrentPeriodStart(), now);
        String metric = request.metric().trim().toLowerCase(Locale.ROOT);

        Optional<UsageEvent> existing = usageEventRepository
                .findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey);
        if (existing.isPresent()) {
            return resolveExisting(
                    existing.get(),
                    request.subscriptionId(),
                    metric,
                    request.quantity(),
                    eventTimeToMatch);
        }

        UsageEvent event = new UsageEvent(
                tenantId,
                request.subscriptionId(),
                metric,
                request.quantity(),
                eventTime,
                idempotencyKey);
        try {
            UsageEvent saved = usageEventRepository.saveAndFlush(event);
            return new UsageResult(UsageEventResponse.from(saved), false);
        } catch (DataIntegrityViolationException exception) {
            Optional<UsageEvent> winner = usageEventRepository
                    .findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey);
            if (winner.isEmpty()) {
                throw exception;
            }
            return resolveExisting(
                    winner.get(),
                    request.subscriptionId(),
                    metric,
                    request.quantity(),
                    eventTimeToMatch);
        }
    }

    public List<UsageSummaryItem> summarize(
            Long subscriptionId,
            Instant from,
            Instant to) {
        Long tenantId = TenantContext.get();
        Subscription subscription = findSubscription(subscriptionId, tenantId);
        Instant start = from == null ? subscription.getCurrentPeriodStart() : from;
        Instant end = to == null ? Instant.now(clock) : to;
        if (!start.isBefore(end)) {
            throw new UsageValidationException("'from' must be before 'to'");
        }

        return usageEventRepository.summarize(tenantId, subscriptionId, start, end);
    }

    private Subscription findSubscription(Long subscriptionId, Long tenantId) {
        return subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
    }

    private UsageResult resolveExisting(
            UsageEvent existing,
            Long subscriptionId,
            String metric,
            Long quantity,
            Instant eventTime) {
        if (!existing.hasSameData(subscriptionId, metric, quantity, eventTime)) {
            throw new ConflictException(IDEMPOTENCY_CONFLICT);
        }
        return new UsageResult(UsageEventResponse.from(existing), true);
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new UsageValidationException("Idempotency-Key must be between 1 and 100 characters");
        }
    }

    private void validateEventTime(Instant eventTime, Instant periodStart, Instant now) {
        if (eventTime.isAfter(now.plusSeconds(FUTURE_TOLERANCE_SECONDS))) {
            throw new UsageValidationException("eventTime cannot be more than 5 minutes in the future");
        }
        if (eventTime.isBefore(periodStart)) {
            throw new UsageValidationException("eventTime cannot be before the current period start");
        }
    }
}
