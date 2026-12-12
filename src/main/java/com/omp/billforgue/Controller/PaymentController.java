package com.omp.billforgue.Controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.omp.billforgue.Common.TenantContext;
import com.omp.billforgue.Dto.PayRequest;
import com.omp.billforgue.Dto.PaymentResponse;
import com.omp.billforgue.Service.PaymentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/invoices")
@Tag(name = "Payments", description = "Simulated invoice payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @Operation(summary = "Simulate payment for an invoice")
    public ResponseEntity<PaymentResponse> pay(
            @PathVariable Long id,
            @Valid @RequestBody PayRequest request) {
        return ResponseEntity.ok(paymentService.pay(TenantContext.get(), id, request));
    }
}
