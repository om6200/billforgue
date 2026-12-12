package com.omp.billforgue.Controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.omp.billforgue.Dto.SubscriptionRequest;
import com.omp.billforgue.Dto.SubscriptionResponse;
import com.omp.billforgue.Dto.CancelSubscriptionRequest;
import com.omp.billforgue.Dto.ChangeSubscriptionPlanRequest;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Service.SubscriptionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/subscriptions")
@Tag(name = "Subscriptions", description = "Tenant-scoped subscription management")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PostMapping
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @Operation(summary = "Create a subscription")
    public ResponseEntity<SubscriptionResponse> create(
            @Valid @RequestBody SubscriptionRequest request) {
        SubscriptionResponse subscription = subscriptionService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(subscription);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'TENANT_USER')")
    @Operation(summary = "List subscriptions")
    public Page<SubscriptionResponse> findAll(
            @RequestParam(required = false) SubscriptionStatus status,
            @RequestParam(required = false) Long customerId,
            @PageableDefault(size = 20) Pageable pageable) {
        return subscriptionService.findAll(status, customerId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'TENANT_USER')")
    @Operation(summary = "Get a subscription")
    public SubscriptionResponse findById(@PathVariable Long id) {
        return subscriptionService.findById(id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @Operation(summary = "Cancel a subscription")
    public SubscriptionResponse cancel(
            @PathVariable Long id,
            @Valid @RequestBody CancelSubscriptionRequest request) {
        return subscriptionService.cancel(id, request);
    }

    @PostMapping("/{id}/change-plan")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @Operation(summary = "Schedule a subscription plan change")
    public SubscriptionResponse changePlan(
            @PathVariable Long id,
            @Valid @RequestBody ChangeSubscriptionPlanRequest request) {
        return subscriptionService.changePlan(id, request);
    }
}
