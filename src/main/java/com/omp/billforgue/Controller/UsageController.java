package com.omp.billforgue.Controller;

import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.omp.billforgue.Dto.UsageEventResponse;
import com.omp.billforgue.Dto.UsageRequest;
import com.omp.billforgue.Dto.UsageResult;
import com.omp.billforgue.Dto.UsageSummaryItem;
import com.omp.billforgue.Service.UsageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/usage")
@Tag(name = "Usage", description = "Tenant-scoped usage events and summaries")
public class UsageController {

    private final UsageService usageService;

    public UsageController(UsageService usageService) {
        this.usageService = usageService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'TENANT_USER')")
    @Operation(summary = "Record a usage event")
    public ResponseEntity<UsageEventResponse> record(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody UsageRequest request) {
        UsageResult result = usageService.record(idempotencyKey, request);
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .header("Idempotent-Replay", Boolean.toString(result.replayed()))
                .body(result.response());
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'TENANT_USER')")
    @Operation(summary = "Summarize usage by metric")
    public List<UsageSummaryItem> summarize(
            @RequestParam Long subscriptionId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return usageService.summarize(subscriptionId, from, to);
    }
}
