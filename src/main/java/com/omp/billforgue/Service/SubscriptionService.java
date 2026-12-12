package com.omp.billforgue.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Common.TenantContext;
import com.omp.billforgue.Dto.CancelSubscriptionRequest;
import com.omp.billforgue.Dto.ChangeSubscriptionPlanRequest;
import com.omp.billforgue.Dto.SubscriptionRequest;
import com.omp.billforgue.Dto.SubscriptionResponse;
import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;

@Service
public class SubscriptionService {

    private static final int MAX_PAGE_SIZE = 100;

    private final SubscriptionRepository subscriptionRepository;
    private final CustomerRepository customerRepository;
    private final PlanRepository planRepository;
    private final Clock clock;

    public SubscriptionService(
            SubscriptionRepository subscriptionRepository,
            CustomerRepository customerRepository,
            PlanRepository planRepository,
            Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.customerRepository = customerRepository;
        this.planRepository = planRepository;
        this.clock = clock;
    }

    @Transactional
    public SubscriptionResponse create(SubscriptionRequest request) {
        Long tenantId = TenantContext.get();
        Customer customer = customerRepository
                .findByIdAndTenantIdAndDeletedFalse(request.customerId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Plan plan = planRepository
                .findByIdAndTenantIdAndDeletedFalse(request.planId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));

        if (!plan.isActive()) {
            throw new ConflictException("Cannot create a subscription for an inactive plan");
        }
        if (subscriptionRepository.existsByTenantIdAndCustomerIdAndPlanIdAndStatusNot(
                tenantId, customer.getId(), plan.getId(), SubscriptionStatus.CANCELLED)) {
            throw new ConflictException("A live subscription already exists for this customer and plan");
        }

        ZonedDateTime now = ZonedDateTime.now(clock);
        Instant periodStart = now.toInstant();
        Instant trialEnd = null;
        Instant periodEnd;
        SubscriptionStatus status;

        if (plan.getTrialDays() > 0) {
            status = SubscriptionStatus.TRIAL;
            trialEnd = now.plusDays(plan.getTrialDays()).toInstant();
            periodEnd = trialEnd;
        } else {
            status = SubscriptionStatus.ACTIVE;
            periodEnd = plan.getBillingInterval() == BillingInterval.MONTHLY
                    ? now.plusMonths(1).toInstant()
                    : now.plusYears(1).toInstant();
        }

        Subscription subscription = new Subscription(
                tenantId, customer, plan, status, trialEnd, periodStart, periodEnd);
        return SubscriptionResponse.from(subscriptionRepository.save(subscription));
    }

    @Transactional(readOnly = true)
    public Page<SubscriptionResponse> findAll(
            SubscriptionStatus status,
            Long customerId,
            Pageable pageable) {
        Long tenantId = TenantContext.get();
        Page<Subscription> subscriptions = subscriptionRepository.findAllByTenantId(
                tenantId, status, customerId, boundPageSize(pageable));
        Map<Long, String> nextPlanNames = new HashMap<>();
        List<Long> subscriptionIds = new ArrayList<>();
        for (Subscription subscription : subscriptions.getContent()) {
            if (subscription.getNextPlanId() != null) {
                subscriptionIds.add(subscription.getId());
            }
        }
        if (!subscriptionIds.isEmpty()) {
            for (SubscriptionRepository.NextPlanName nextPlanName
                    : subscriptionRepository.findNextPlanNames(tenantId, subscriptionIds)) {
                nextPlanNames.put(
                        nextPlanName.getSubscriptionId(),
                        nextPlanName.getNextPlanName());
            }
        }
        return subscriptions.map(subscription -> SubscriptionResponse.from(
                subscription, nextPlanNames.get(subscription.getId())));
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse findById(Long id) {
        Long tenantId = TenantContext.get();
        Subscription subscription = subscriptionRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
        return toResponse(subscription, tenantId);
    }

    @Transactional
    public SubscriptionResponse cancel(Long id, CancelSubscriptionRequest request) {
        Long tenantId = TenantContext.get();
        Subscription subscription = findSubscription(id, tenantId);

        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ConflictException("Subscription is already cancelled");
        }

        if (request.atPeriodEnd()) {
            if (!subscription.isCancelAtPeriodEnd()) {
                subscription.scheduleCancellation();
            }
        } else {
            subscription.cancelImmediately(Instant.now(clock));
        }

        subscriptionRepository.saveAndFlush(subscription);
        return toResponse(subscription, tenantId);
    }

    @Transactional
    public SubscriptionResponse changePlan(Long id, ChangeSubscriptionPlanRequest request) {
        Long tenantId = TenantContext.get();
        Subscription subscription = findSubscription(id, tenantId);
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ConflictException("Cannot change the plan of a cancelled subscription");
        }

        Plan newPlan = planRepository
                .findByIdAndTenantIdAndDeletedFalse(request.newPlanId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));
        if (!newPlan.isActive()) {
            throw new ConflictException("Cannot change to an inactive plan");
        }
        if (newPlan.getId().equals(subscription.getPlan().getId())) {
            throw new ConflictException("The new plan is already the current plan");
        }
        if (!newPlan.getCurrency().equalsIgnoreCase(subscription.getPlan().getCurrency())) {
            throw new ConflictException("Subscription plans must use the same currency");
        }

        subscription.schedulePlanChange(newPlan.getId());
        subscriptionRepository.saveAndFlush(subscription);
        return SubscriptionResponse.from(subscription, newPlan.getName());
    }

    private Subscription findSubscription(Long id, Long tenantId) {
        return subscriptionRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
    }

    private SubscriptionResponse toResponse(Subscription subscription, Long tenantId) {
        String nextPlanName = null;
        if (subscription.getNextPlanId() != null) {
            Optional<Plan> nextPlan = planRepository
                    .findByIdAndTenantIdAndDeletedFalse(subscription.getNextPlanId(), tenantId);
            if (nextPlan.isPresent()) {
                nextPlanName = nextPlan.get().getName();
            }
        }
        return SubscriptionResponse.from(subscription, nextPlanName);
    }

    private Pageable boundPageSize(Pageable pageable) {
        int size = Math.max(1, Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
        return PageRequest.of(pageable.getPageNumber(), size, pageable.getSort());
    }
}
