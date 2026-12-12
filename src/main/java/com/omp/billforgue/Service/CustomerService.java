package com.omp.billforgue.Service;

import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Common.TenantContext;
import com.omp.billforgue.Dto.CustomerRequest;
import com.omp.billforgue.Dto.CustomerResponse;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Repository.CustomerRepository;

@Service
public class CustomerService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        Long tenantId = TenantContext.get();
        String email = normalizeEmail(request.email());
        ensureEmailIsAvailable(tenantId, email);

        Customer customer = new Customer(
                tenantId,
                request.name().trim(),
                email,
                normalizePhone(request.phone()));
        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> search(String query, Pageable pageable) {
        Long tenantId = TenantContext.get();
        String searchTerm = query == null ? "" : query.trim();
        Page<Customer> customers = customerRepository.search(
                tenantId, searchTerm, boundPageSize(pageable));
        return customers.map(CustomerResponse::from);
    }

    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return CustomerResponse.from(findCustomer(id, TenantContext.get()));
    }

    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request) {
        Long tenantId = TenantContext.get();
        Customer customer = findCustomer(id, tenantId);
        String email = normalizeEmail(request.email());

        if (!customer.getEmail().equalsIgnoreCase(email)
                && customerRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedFalseAndIdNot(
                        tenantId, email, id)) {
            throw duplicateEmail();
        }

        customer.update(
                request.name().trim(),
                email,
                normalizePhone(request.phone()));
        return CustomerResponse.from(customerRepository.saveAndFlush(customer));
    }

    @Transactional
    public void delete(Long id) {
        findCustomer(id, TenantContext.get()).softDelete();
    }

    private Customer findCustomer(Long id, Long tenantId) {
        return customerRepository.findByIdAndTenantIdAndDeletedFalse(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    private void ensureEmailIsAvailable(Long tenantId, String email) {
        if (customerRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedFalse(tenantId, email)) {
            throw duplicateEmail();
        }
    }

    private ConflictException duplicateEmail() {
        return new ConflictException("A customer with this email already exists");
    }

    private Pageable boundPageSize(Pageable pageable) {
        int size = Math.max(1, Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
        return PageRequest.of(pageable.getPageNumber(), size, pageable.getSort());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        return phone == null || phone.isBlank() ? null : phone.trim();
    }
}
