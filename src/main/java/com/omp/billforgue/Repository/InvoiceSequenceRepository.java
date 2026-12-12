package com.omp.billforgue.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.InvoiceSequence;

import jakarta.persistence.LockModeType;

public interface InvoiceSequenceRepository extends JpaRepository<InvoiceSequence, Long> {

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO invoice_sequences (tenant_id, year, last_value)
            VALUES (:tenantId, :year, 0)
            ON CONFLICT (tenant_id, year) DO NOTHING
            """, nativeQuery = true)
    void createSequenceIfMissing(
            @Param("tenantId") Long tenantId,
            @Param("year") int year);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InvoiceSequence> findByTenantIdAndYear(Long tenantId, int year);
}
