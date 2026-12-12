package com.omp.billforgue.Repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.omp.billforgue.Entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByIdAndTenantIdAndDeletedFalse(Long id, Long tenantId);

    boolean existsByTenantIdAndEmailIgnoreCaseAndDeletedFalse(Long tenantId, String email);

    boolean existsByTenantIdAndEmailIgnoreCaseAndDeletedFalseAndIdNot(
            Long tenantId, String email, Long id);

    @Query("""
            select customer
            from Customer customer
            where customer.tenantId = :tenantId
              and customer.deleted = false
              and (
                  lower(customer.name) like lower(concat('%', :q, '%'))
                  or lower(customer.email) like lower(concat('%', :q, '%'))
              )
            """)
    Page<Customer> search(
            @Param("tenantId") Long tenantId,
            @Param("q") String query,
            Pageable pageable);
}
