package com.omp.billforgue.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.omp.billforgue.Dto.UsageSummaryItem;
import com.omp.billforgue.Entity.UsageEvent;

public interface UsageEventRepository extends JpaRepository<UsageEvent, Long> {

    Optional<UsageEvent> findByTenantIdAndIdempotencyKey(Long tenantId, String idempotencyKey);

    @Query("""
            select new com.omp.billforgue.Dto.UsageSummaryItem(
                event.metric, sum(event.quantity), count(event))
            from UsageEvent event
            where event.tenantId = :tenantId
              and event.subscriptionId = :subscriptionId
              and event.eventTime >= :from
              and event.eventTime < :to
            group by event.metric
            order by event.metric
            """)
    List<UsageSummaryItem> summarize(
            @Param("tenantId") Long tenantId,
            @Param("subscriptionId") Long subscriptionId,
            @Param("from") Instant from,
            @Param("to") Instant to);
}
