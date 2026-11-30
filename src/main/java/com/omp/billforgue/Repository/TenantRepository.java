package com.omp.billforgue.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.omp.billforgue.Entity.Tenant;

@Repository 
public interface TenantRepository extends JpaRepository<Tenant, Long> {
    boolean existsBySlug(String slug);

    
}
