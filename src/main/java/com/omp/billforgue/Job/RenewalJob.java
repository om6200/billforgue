package com.omp.billforgue.Job;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Repository.SubscriptionRenewalRepository;
import com.omp.billforgue.Service.RenewalService;

@Component
public class RenewalJob {

    private static final Logger log = LoggerFactory.getLogger(RenewalJob.class);

    private static final List<SubscriptionStatus> RENEWABLE_STATUSES = List.of(
            SubscriptionStatus.TRIAL,
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.PAST_DUE);

    private final SubscriptionRenewalRepository renewalRepository;
    private final RenewalService renewalService;
    private final Clock clock;

    public RenewalJob(
            SubscriptionRenewalRepository renewalRepository,
            RenewalService renewalService,
            Clock clock) {
        this.renewalRepository = renewalRepository;
        this.renewalService = renewalService;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.billing.cron:0 0 * * * *}")
    public void renewDueSubscriptions() {
        List<Subscription> dueSubscriptions = renewalRepository
                .findByCurrentPeriodEndLessThanEqualAndStatusIn(
                        Instant.now(clock), RENEWABLE_STATUSES);

        for (Subscription subscription : dueSubscriptions) {
            try {
                renewalService.renew(subscription.getTenantId(), subscription.getId());
            } catch (Exception exception) {
                log.error(
                        "Could not renew subscription {} for tenant {}",
                        subscription.getId(),
                        subscription.getTenantId(),
                        exception);
            }
        }
    }
}
