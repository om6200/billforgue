package com.omp.billforgue.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.omp.billforgue.Entity.Plan;

public interface PlanRepository extends JpaRepository<Plan, Long> {

    boolean existsByTenantIdAndCode(Long tenantId, String code);

    boolean existsByTenantIdAndCodeAndIdNot(Long tenantId, String code, Long id);

    Page<Plan> findAllByTenantIdAndDeletedFalse(Long tenantId, Pageable pageable);

    Page<Plan> findAllByTenantIdAndActiveAndDeletedFalse(
            Long tenantId, boolean active, Pageable pageable);

    java.util.Optional<Plan> findByIdAndTenantIdAndDeletedFalse(Long id, Long tenantId);
}
