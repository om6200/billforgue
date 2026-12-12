package com.omp.billforgue.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Repository.InvoiceRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;

@Service
public class RenewalService {

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final PlanRepository planRepository;
    private final InvoiceService invoiceService;
    private final Clock clock;

    public RenewalService(
            SubscriptionRepository subscriptionRepository,
            InvoiceRepository invoiceRepository,
            PlanRepository planRepository,
            InvoiceService invoiceService,
            Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.planRepository = planRepository;
        this.invoiceService = invoiceService;
        this.clock = clock;
    }

    @Transactional
    public void renew(Long tenantId, Long subscriptionId) {
        Subscription subscription = subscriptionRepository
                .findByIdAndTenantId(subscriptionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        Instant now = Instant.now(clock);
        Instant oldPeriodEnd = subscription.getCurrentPeriodEnd();
        if (oldPeriodEnd.isAfter(now)) {
            return;
        }

        if (subscription.isCancelAtPeriodEnd()) {
            subscription.cancelImmediately(now);
            return;
        }

        if (subscription.getStatus() == SubscriptionStatus.TRIAL) {
            subscription.transitionTo(SubscriptionStatus.ACTIVE);
            advancePeriod(subscription, oldPeriodEnd, subscription.getPlan());
            return;
        }

        if (subscription.getStatus() != SubscriptionStatus.ACTIVE
                && subscription.getStatus() != SubscriptionStatus.PAST_DUE) {
            return;
        }

        Long currentSubscriptionId = subscription.getId();
        if (!invoiceRepository.existsBySubscriptionIdAndPeriodStart(
                currentSubscriptionId, subscription.getCurrentPeriodStart())) {
            invoiceService.generate(tenantId, subscriptionId);
        }

        Plan periodPlan = subscription.getPlan();
        if (subscription.getNextPlanId() != null) {
            Optional<Plan> nextPlan = planRepository.findByIdAndTenantIdAndDeletedFalse(
                    subscription.getNextPlanId(), tenantId);
            if (nextPlan.isEmpty()) {
                throw new ResourceNotFoundException("Scheduled plan not found");
            }
            periodPlan = nextPlan.get();
            subscription.changePlan(periodPlan);
            subscription.clearNextPlan();
        }

        advancePeriod(subscription, oldPeriodEnd, periodPlan);
    }

    private void advancePeriod(Subscription subscription, Instant periodStart, Plan plan) {
        ZonedDateTime start = periodStart.atZone(ZoneOffset.UTC);
        ZonedDateTime end = plan.getBillingInterval() == BillingInterval.MONTHLY
                ? start.plusMonths(1)
                : start.plusYears(1);
        subscription.updatePeriod(periodStart, end.toInstant());
    }
}
