package com.omp.billforgue.Repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    @EntityGraph(attributePaths = {"customer", "plan"})
    Optional<Subscription> findByIdAndTenantId(Long id, Long tenantId);

    @EntityGraph(attributePaths = {"customer", "plan"})
    @Query("""
            select subscription
            from Subscription subscription
            where subscription.tenantId = :tenantId
              and (:status is null or subscription.status = :status)
              and (:customerId is null or subscription.customer.id = :customerId)
            """)
    Page<Subscription> findAllByTenantId(
            @Param("tenantId") Long tenantId,
            @Param("status") SubscriptionStatus status,
            @Param("customerId") Long customerId,
            Pageable pageable);

    boolean existsByTenantIdAndCustomerIdAndPlanIdAndStatusNot(
            Long tenantId,
            Long customerId,
            Long planId,
            SubscriptionStatus status);

    @Query("""
            select subscription.id as subscriptionId, nextPlan.name as nextPlanName
            from Subscription subscription
            left join Plan nextPlan
              on nextPlan.id = subscription.nextPlanId
             and nextPlan.tenantId = subscription.tenantId
            where subscription.tenantId = :tenantId
              and subscription.id in :subscriptionIds
              and subscription.nextPlanId is not null
              and nextPlan.id is not null
            """)
    List<NextPlanName> findNextPlanNames(
            @Param("tenantId") Long tenantId,
            @Param("subscriptionIds") Collection<Long> subscriptionIds);

    interface NextPlanName {
        Long getSubscriptionId();
        String getNextPlanName();
    }
}
