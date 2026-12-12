package com.omp.billforgue.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.hibernate.exception.ConstraintViolationException;

import com.omp.billforgue.Billing.InvoiceCalculator;
import com.omp.billforgue.Billing.InvoiceCalculator.Calculation;
import com.omp.billforgue.Billing.InvoiceCalculator.CalculatedLineItem;
import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Dto.InvoiceDetailResponse;
import com.omp.billforgue.Dto.InvoiceSummaryResponse;
import com.omp.billforgue.Dto.UsageSummaryItem;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceSequence;
import com.omp.billforgue.Entity.InvoiceStatus;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Repository.InvoiceRepository;
import com.omp.billforgue.Repository.InvoiceSequenceRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.UsageEventRepository;

@Service
public class InvoiceService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String PERIOD_UNIQUE_CONSTRAINT = "uq_invoices_subscription_period";

    private final InvoiceRepository invoiceRepository;
    private final InvoiceSequenceRepository sequenceRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final UsageEventRepository usageEventRepository;
    private final InvoiceCalculator calculator;
    private final Clock clock;
    private final BigDecimal taxRate;
    private final int dueDays;

    public InvoiceService(
            InvoiceRepository invoiceRepository,
            InvoiceSequenceRepository sequenceRepository,
            SubscriptionRepository subscriptionRepository,
            UsageEventRepository usageEventRepository,
            Clock clock,
            @Value("${app.billing.tax-rate:18.00}") BigDecimal taxRate,
            @Value("${app.billing.due-days:14}") int dueDays) {
        this.invoiceRepository = invoiceRepository;
        this.sequenceRepository = sequenceRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.usageEventRepository = usageEventRepository;
        this.clock = clock;
        this.taxRate = taxRate;
        this.dueDays = dueDays;
        this.calculator = new InvoiceCalculator();
    }

    @Transactional
    public InvoiceDetailResponse generate(Long tenantId, Long subscriptionId) {
        Subscription subscription = subscriptionRepository
                .findByIdAndTenantId(subscriptionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        if (subscription.getStatus() == SubscriptionStatus.TRIAL) {
            throw new ConflictException("Trial has not ended");
        }
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new ConflictException("Cannot invoice a cancelled subscription");
        }
        if (invoiceRepository.existsByTenantIdAndSubscriptionIdAndPeriodStart(
                tenantId, subscription.getId(), subscription.getCurrentPeriodStart())) {
            throw duplicateInvoice();
        }

        Instant periodStart = subscription.getCurrentPeriodStart();
        Instant periodEnd = subscription.getCurrentPeriodEnd();
        long totalUsage = totalUsage(tenantId, subscription.getId(), periodStart, periodEnd);
        Calculation calculation = calculator.calculate(
                subscription.getPlan().getName(),
                periodStart,
                periodEnd,
                subscription.getPlan().getBasePrice(),
                subscription.getPlan().getIncludedUnits(),
                subscription.getPlan().getOveragePricePerUnit(),
                totalUsage,
                taxRate);

        Instant issuedAt = Instant.now(clock);
        String invoiceNumber = nextInvoiceNumber(tenantId, issuedAt);
        Customer customer = subscription.getCustomer();
        Invoice invoice = new Invoice(
                tenantId,
                customer,
                subscription.getId(),
                invoiceNumber,
                periodStart,
                periodEnd,
                subscription.getPlan().getCurrency(),
                calculation.subtotal(),
                taxRate,
                calculation.tax(),
                calculation.total(),
                InvoiceStatus.OPEN,
                issuedAt.plusSeconds(dueDays * 24L * 60L * 60L));

        for (CalculatedLineItem lineItem : calculation.lineItems()) {
            invoice.addLineItem(
                    lineItem.description(),
                    lineItem.quantity(),
                    lineItem.unitPrice(),
                    lineItem.amount());
        }

        try {
            Invoice saved = invoiceRepository.saveAndFlush(invoice);
            return InvoiceDetailResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicatePeriod(exception)) {
                throw duplicateInvoice();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public Page<InvoiceSummaryResponse> findAll(
            Long tenantId,
            InvoiceStatus status,
            Long customerId,
            Pageable pageable) {
        Page<Invoice> invoices = invoiceRepository.findAllForTenant(
                tenantId, status, customerId, boundPageSize(pageable));
        return invoices.map(InvoiceSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public InvoiceDetailResponse findById(Long tenantId, Long id) {
        Invoice invoice = invoiceRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        return InvoiceDetailResponse.from(invoice);
    }

    private long totalUsage(Long tenantId, Long subscriptionId, Instant from, Instant to) {
        List<UsageSummaryItem> summary = usageEventRepository.summarize(
                tenantId, subscriptionId, from, to);
        long total = 0;
        for (UsageSummaryItem item : summary) {
            total = Math.addExact(total, item.totalQuantity());
        }
        return total;
    }

    private String nextInvoiceNumber(Long tenantId, Instant periodStart) {
        int year = periodStart.atZone(ZoneOffset.UTC).getYear();
        sequenceRepository.createSequenceIfMissing(tenantId, year);
        InvoiceSequence sequence = sequenceRepository.findByTenantIdAndYear(tenantId, year)
                .orElseThrow(() -> new IllegalStateException("Invoice sequence was not created"));
        return "INV-%d-%04d".formatted(year, sequence.nextValue());
    }

    private Pageable boundPageSize(Pageable pageable) {
        int size = Math.max(1, Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
        return PageRequest.of(pageable.getPageNumber(), size, pageable.getSort());
    }

    private ConflictException duplicateInvoice() {
        return new ConflictException("An invoice already exists for this subscription period");
    }

    private boolean isDuplicatePeriod(DataIntegrityViolationException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation
                    && PERIOD_UNIQUE_CONSTRAINT.equalsIgnoreCase(violation.getConstraintName())) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
