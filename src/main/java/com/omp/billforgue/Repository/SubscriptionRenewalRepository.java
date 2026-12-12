package com.omp.billforgue.Repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;

public interface SubscriptionRenewalRepository extends JpaRepository<Subscription, Long> {

    @EntityGraph(attributePaths = {"customer", "plan"})
    List<Subscription> findByCurrentPeriodEndLessThanEqualAndStatusIn(
            Instant now,
            List<SubscriptionStatus> statuses);
}
