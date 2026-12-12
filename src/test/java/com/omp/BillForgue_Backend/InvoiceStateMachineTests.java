package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.omp.billforgue.Common.IllegalStateTransitionException;
import com.omp.billforgue.Entity.InvoiceStateMachine;
import com.omp.billforgue.Entity.InvoiceStatus;

class InvoiceStateMachineTests {

    private final InvoiceStateMachine stateMachine = new InvoiceStateMachine();

    @Test
    void onlyAllowsValidInvoiceStatusChanges() {
        assertTrue(stateMachine.canTransition(InvoiceStatus.OPEN, InvoiceStatus.PAID));
        assertTrue(stateMachine.canTransition(InvoiceStatus.OPEN, InvoiceStatus.FAILED));
        assertTrue(stateMachine.canTransition(InvoiceStatus.OPEN, InvoiceStatus.VOID));
        assertTrue(stateMachine.canTransition(InvoiceStatus.FAILED, InvoiceStatus.PAID));
        assertTrue(stateMachine.canTransition(InvoiceStatus.FAILED, InvoiceStatus.VOID));
        assertFalse(stateMachine.canTransition(InvoiceStatus.PAID, InvoiceStatus.OPEN));
        assertFalse(stateMachine.canTransition(InvoiceStatus.VOID, InvoiceStatus.FAILED));
    }

    @Test
    void rejectsTransitionsNotInTheStateMachine() {
        assertDoesNotThrow(() ->
                stateMachine.assertTransition(InvoiceStatus.OPEN, InvoiceStatus.FAILED));
        assertThrows(IllegalStateTransitionException.class, () ->
                stateMachine.assertTransition(InvoiceStatus.PAID, InvoiceStatus.OPEN));
    }
}
