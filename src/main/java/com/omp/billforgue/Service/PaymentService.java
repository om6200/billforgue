package com.omp.billforgue.Service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Common.ConflictException;
import com.omp.billforgue.Common.ResourceNotFoundException;
import com.omp.billforgue.Dto.PayRequest;
import com.omp.billforgue.Dto.PaymentResponse;
import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceStatus;
import com.omp.billforgue.Entity.Payment;
import com.omp.billforgue.Entity.PaymentSimulation;
import com.omp.billforgue.Entity.PaymentStatus;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Repository.InvoiceRepository;
import com.omp.billforgue.Repository.PaymentRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;

@Service
public class PaymentService {

    private static final String SIMULATED_FAILURE_REASON = "Simulated failure";

    private final InvoiceRepository invoiceRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;

    public PaymentService(
            InvoiceRepository invoiceRepository,
            SubscriptionRepository subscriptionRepository,
            PaymentRepository paymentRepository) {
        this.invoiceRepository = invoiceRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public PaymentResponse pay(Long tenantId, Long invoiceId, PayRequest request) {
        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ConflictException("Invoice has already been paid");
        }
        if (invoice.getStatus() != InvoiceStatus.OPEN
                && invoice.getStatus() != InvoiceStatus.FAILED) {
            throw new ConflictException("Only open or failed invoices can be paid");
        }

        Subscription subscription = subscriptionRepository
                .findByIdAndTenantId(invoice.getSubscriptionId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        boolean successful = request.simulate() == PaymentSimulation.SUCCESS;
        PaymentStatus paymentStatus = successful ? PaymentStatus.SUCCESS : PaymentStatus.FAILED;
        String failureReason = successful ? null : SIMULATED_FAILURE_REASON;
        Payment payment = paymentRepository.save(new Payment(
                tenantId, invoice.getId(), invoice.getTotal(), paymentStatus, failureReason));

        if (successful) {
            invoice.transitionTo(InvoiceStatus.PAID);
            if (subscription.getStatus() == SubscriptionStatus.PAST_DUE) {
                subscription.transitionTo(SubscriptionStatus.ACTIVE);
            }
        } else {
            if (invoice.getStatus() != InvoiceStatus.FAILED) {
                invoice.transitionTo(InvoiceStatus.FAILED);
            }
            if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
                subscription.transitionTo(SubscriptionStatus.PAST_DUE);
            }
        }

        return new PaymentResponse(
                payment.getId(),
                invoice.getId(),
                invoice.getTotal(),
                paymentStatus,
                invoice.getStatus(),
                subscription.getStatus());
    }
}
