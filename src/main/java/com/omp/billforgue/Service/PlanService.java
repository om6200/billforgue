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
import com.omp.billforgue.Dto.PlanRequest;
import com.omp.billforgue.Dto.PlanResponse;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Repository.PlanRepository;

@Service
public class PlanService {

    private static final int MAX_PAGE_SIZE = 100;

    private final PlanRepository planRepository;

    public PlanService(PlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    @Transactional
    public PlanResponse create(PlanRequest request) {
        Long tenantId = TenantContext.get();
        String code = normalizeCode(request.code());
        ensureCodeIsAvailable(tenantId, code);

        Plan plan = new Plan(
                tenantId,
                request.name().trim(),
                code,
                request.billingInterval(),
                request.basePrice(),
                normalizeCurrency(request.currency()),
                request.includedUnits(),
                request.overagePricePerUnit(),
                request.trialDays(),
                request.active());

        return PlanResponse.from(planRepository.save(plan));
    }

    @Transactional(readOnly = true)
    public Page<PlanResponse> findAll(Boolean active, Pageable pageable) {
        Long tenantId = TenantContext.get();
        Pageable boundedPageable = boundPageSize(pageable);
        Page<Plan> plans = active == null
                ? planRepository.findAllByTenantIdAndDeletedFalse(tenantId, boundedPageable)
                : planRepository.findAllByTenantIdAndActiveAndDeletedFalse(
                        tenantId, active, boundedPageable);

        return plans.map(PlanResponse::from);
    }

    @Transactional(readOnly = true)
    public PlanResponse findById(Long id) {
        return PlanResponse.from(findPlan(id, TenantContext.get()));
    }

    @Transactional
    public PlanResponse update(Long id, PlanRequest request) {
        Long tenantId = TenantContext.get();
        Plan plan = findPlan(id, tenantId);
        String code = normalizeCode(request.code());
        if (!plan.getCode().equals(code)) {
            ensureCodeIsAvailable(tenantId, code);
        }

        plan.update(
                request.name().trim(),
                code,
                request.billingInterval(),
                request.basePrice(),
                normalizeCurrency(request.currency()),
                request.includedUnits(),
                request.overagePricePerUnit(),
                request.trialDays(),
                request.active());

        return PlanResponse.from(planRepository.saveAndFlush(plan));
    }

    @Transactional
    public void delete(Long id) {
        Plan plan = findPlan(id, TenantContext.get());
        plan.softDelete();
    }

    private Plan findPlan(Long id, Long tenantId) {
        return planRepository.findByIdAndTenantIdAndDeletedFalse(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found"));
    }

    private void ensureCodeIsAvailable(Long tenantId, String code) {
        if (planRepository.existsByTenantIdAndCode(tenantId, code)) {
            throw new ConflictException("A plan with this code already exists");
        }
    }

    private Pageable boundPageSize(Pageable pageable) {
        int size = Math.max(1, Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
        return PageRequest.of(pageable.getPageNumber(), size, pageable.getSort());
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeCurrency(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }
}
