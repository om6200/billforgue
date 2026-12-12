package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.omp.billforgue.Common.IllegalStateTransitionException;
import com.omp.billforgue.Entity.SubscriptionStateMachine;
import com.omp.billforgue.Entity.SubscriptionStatus;

class SubscriptionStateMachineTests {

    private final SubscriptionStateMachine stateMachine = new SubscriptionStateMachine();

    @Test
    void allowsOnlyTheSpecifiedTransitions() {
        assertTrue(stateMachine.canTransition(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE));
        assertTrue(stateMachine.canTransition(
                SubscriptionStatus.TRIAL, SubscriptionStatus.CANCELLED));
        assertTrue(stateMachine.canTransition(
                SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE));
        assertTrue(stateMachine.canTransition(
                SubscriptionStatus.PAST_DUE, SubscriptionStatus.ACTIVE));
        assertFalse(stateMachine.canTransition(
                SubscriptionStatus.CANCELLED, SubscriptionStatus.ACTIVE));
        assertFalse(stateMachine.canTransition(
                SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIAL));
    }

    @Test
    void assertTransitionRejectsForbiddenMoves() {
        assertDoesNotThrow(() ->
                stateMachine.assertTransition(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE));
        assertThrows(IllegalStateTransitionException.class, () ->
                stateMachine.assertTransition(SubscriptionStatus.CANCELLED, SubscriptionStatus.ACTIVE));
    }
}
