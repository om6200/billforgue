package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.InvoiceRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Job.RenewalJob;
import com.omp.billforgue.Service.InvoiceService;
import com.omp.billforgue.Service.RenewalService;
import com.omp.billforgue.billforgue;

@SpringBootTest(classes = billforgue.class)
@Transactional
class RenewalServiceIntegrationTests {

    private static final Instant PERIOD_START = Instant.parse("2020-01-01T00:00:00Z");
    private static final Instant PERIOD_END = Instant.parse("2020-02-01T00:00:00Z");

    @Autowired
    private RenewalService renewalService;

    @Autowired
    private RenewalJob renewalJob;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    private Tenant tenant;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        tenant = tenantRepository.saveAndFlush(new Tenant(
                "Renewal " + suffix,
                "renewal-" + suffix,
                "billing-" + suffix + "@test.local"));
    }

    @Test
    void renewsActiveSubscriptionAndCreatesInvoiceForEndedPeriod() {
        Subscription subscription = createSubscription(SubscriptionStatus.ACTIVE);

        renewalService.renew(tenant.getId(), subscription.getId());

        Subscription renewed = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        Invoice invoice = invoiceRepository.findAll().get(0);

        assertEquals(SubscriptionStatus.ACTIVE, renewed.getStatus());
        assertEquals(PERIOD_END, renewed.getCurrentPeriodStart());
        assertEquals(Instant.parse("2020-03-01T00:00:00Z"), renewed.getCurrentPeriodEnd());
        assertEquals(PERIOD_START, invoice.getPeriodStart());
        assertEquals(new BigDecimal("100.00"), invoice.getSubtotal());
    }

    @Test
    void trialMovesIntoFirstPaidPeriodWithoutAnInvoice() {
        Subscription subscription = createSubscription(SubscriptionStatus.TRIAL);

        renewalService.renew(tenant.getId(), subscription.getId());

        Subscription renewed = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.ACTIVE, renewed.getStatus());
        assertEquals(PERIOD_END, renewed.getCurrentPeriodStart());
        assertEquals(Instant.parse("2020-03-01T00:00:00Z"), renewed.getCurrentPeriodEnd());
        assertEquals(0, invoiceRepository.count());
    }

    @Test
    void scheduledCancellationDoesNotCreateAnInvoice() {
        Subscription subscription = createSubscription(SubscriptionStatus.ACTIVE);
        subscription.scheduleCancellation();
        subscriptionRepository.saveAndFlush(subscription);

        renewalService.renew(tenant.getId(), subscription.getId());

        Subscription cancelled = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.CANCELLED, cancelled.getStatus());
        assertNotNull(cancelled.getCancelledAt());
        assertEquals(0, invoiceRepository.count());
    }

    @Test
    void billsOldPlanBeforeApplyingScheduledPlanChange() {
        Subscription subscription = createSubscription(SubscriptionStatus.ACTIVE);
        Plan nextPlan = createPlan("Next plan", new BigDecimal("200.00"), BillingInterval.YEARLY);
        subscription.schedulePlanChange(nextPlan.getId());
        subscriptionRepository.saveAndFlush(subscription);

        renewalService.renew(tenant.getId(), subscription.getId());

        Subscription renewed = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        Invoice invoice = invoiceRepository.findAll().get(0);
        assertEquals(new BigDecimal("100.00"), invoice.getSubtotal());
        assertEquals(nextPlan.getId(), renewed.getPlan().getId());
        assertNull(renewed.getNextPlanId());
        assertEquals(PERIOD_END, renewed.getCurrentPeriodStart());
        assertEquals(Instant.parse("2021-02-01T00:00:00Z"), renewed.getCurrentPeriodEnd());
    }

    @Test
    void skipsExistingInvoiceAndLeavesPastDueStatusUnchanged() {
        Subscription subscription = createSubscription(SubscriptionStatus.PAST_DUE);
        invoiceService.generate(tenant.getId(), subscription.getId());

        renewalService.renew(tenant.getId(), subscription.getId());

        Subscription renewed = subscriptionRepository.findById(subscription.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.PAST_DUE, renewed.getStatus());
        assertEquals(1, invoiceRepository.count());
        assertEquals(PERIOD_END, renewed.getCurrentPeriodStart());
    }

    @Test
    void jobContinuesAfterOneSubscriptionFails() {
        Subscription brokenSubscription = createSubscription(SubscriptionStatus.ACTIVE);
        Plan deletedPlan = createPlan(
                "Deleted scheduled plan", new BigDecimal("200.00"), BillingInterval.MONTHLY);
        deletedPlan.softDelete();
        brokenSubscription.schedulePlanChange(deletedPlan.getId());
        subscriptionRepository.saveAndFlush(brokenSubscription);

        Subscription healthySubscription = createSubscription(SubscriptionStatus.ACTIVE);

        renewalJob.renewDueSubscriptions();

        Subscription renewedHealthy = subscriptionRepository
                .findById(healthySubscription.getId()).orElseThrow();
        Subscription unchangedBroken = subscriptionRepository
                .findById(brokenSubscription.getId()).orElseThrow();
        assertEquals(PERIOD_END, renewedHealthy.getCurrentPeriodStart());
        assertEquals(PERIOD_START, unchangedBroken.getCurrentPeriodStart());
        assertTrue(invoiceRepository.existsBySubscriptionIdAndPeriodStart(
                healthySubscription.getId(), PERIOD_START));
    }

    private Subscription createSubscription(SubscriptionStatus status) {
        Customer customer = customerRepository.saveAndFlush(new Customer(
                tenant.getId(),
                "Customer " + UUID.randomUUID(),
                "customer-" + UUID.randomUUID() + "@test.local",
                null));
        Plan plan = createPlan("Current plan", new BigDecimal("100.00"), BillingInterval.MONTHLY);
        return subscriptionRepository.saveAndFlush(new Subscription(
                tenant.getId(),
                customer,
                plan,
                status,
                null,
                PERIOD_START,
                PERIOD_END));
    }

    private Plan createPlan(String name, BigDecimal price, BillingInterval interval) {
        return planRepository.saveAndFlush(new Plan(
                tenant.getId(),
                name,
                name.toUpperCase().replace(' ', '-') + "-"
                        + UUID.randomUUID().toString().substring(0, 8),
                interval,
                price,
                "INR",
                100,
                BigDecimal.ZERO,
                0,
                true));
    }

}
