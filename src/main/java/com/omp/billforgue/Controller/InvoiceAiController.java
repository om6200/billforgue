package com.omp.billforgue.Controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.omp.billforgue.Service.InvoiceExplainService;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceAiController {

    private final InvoiceExplainService service;

    public InvoiceAiController(InvoiceExplainService service) {
        this.service = service;
    }

    @PostMapping("/{id}/explain")
    public ExplainResponse explain(@PathVariable Long id) {
        return new ExplainResponse(service.explain(id));
    }

    public record ExplainResponse(String explanation) {
    }
}
