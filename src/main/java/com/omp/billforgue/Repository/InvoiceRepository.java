package com.omp.billforgue.Repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceStatus;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByTenantIdAndSubscriptionIdAndPeriodStart(
            Long tenantId, Long subscriptionId, Instant periodStart);

    boolean existsBySubscriptionIdAndPeriodStart(Long subscriptionId, Instant periodStart);

    @EntityGraph(attributePaths = "customer")
    @Query("""
            select invoice
            from Invoice invoice
            where invoice.tenantId = :tenantId
              and (:status is null or invoice.status = :status)
              and (:customerId is null or invoice.customer.id = :customerId)
            """)
    Page<Invoice> findAllForTenant(
            @Param("tenantId") Long tenantId,
            @Param("status") InvoiceStatus status,
            @Param("customerId") Long customerId,
            Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "lineItems"})
    Optional<Invoice> findByIdAndTenantId(Long id, Long tenantId);
}
