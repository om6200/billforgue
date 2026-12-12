package com.omp.billforgue.Entity;

import java.util.Map;
import java.util.Set;

import com.omp.billforgue.Common.IllegalStateTransitionException;

public class InvoiceStateMachine {

    private static final Map<InvoiceStatus, Set<InvoiceStatus>> ALLOWED_TRANSITIONS = Map.of(
            InvoiceStatus.OPEN, Set.of(InvoiceStatus.PAID, InvoiceStatus.FAILED, InvoiceStatus.VOID),
            InvoiceStatus.FAILED, Set.of(InvoiceStatus.PAID, InvoiceStatus.VOID),
            InvoiceStatus.PAID, Set.of(),
            InvoiceStatus.VOID, Set.of());

    public boolean canTransition(InvoiceStatus from, InvoiceStatus to) {
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void assertTransition(InvoiceStatus from, InvoiceStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateTransitionException(
                    "Invoice cannot transition from " + from + " to " + to);
        }
    }
}
