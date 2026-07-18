package com.lanflow.printconnector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintJobStatePolicyTest {
    @Test
    fun admissionIsIdempotentForTheSameJob() {
        assertEquals(
            PrintJobAdmissionDecision.ACCEPT,
            PrintJobStatePolicy.admission(hasActiveJob = false, isSameJob = false),
        )
        assertEquals(
            PrintJobAdmissionDecision.IGNORE_DUPLICATE,
            PrintJobStatePolicy.admission(hasActiveJob = true, isSameJob = true),
        )
        assertEquals(
            PrintJobAdmissionDecision.REJECT_ADDITIONAL,
            PrintJobStatePolicy.admission(hasActiveJob = true, isSameJob = false),
        )
    }

    @Test
    fun recoveryNeverSilentlyReplaysAStartedJob() {
        assertEquals(
            PrintJobRecoveryDecision.PREPARE_PREVIEW,
            PrintJobStatePolicy.recovery(PrintJobLifecycleState.QUEUED),
        )
        assertEquals(
            PrintJobRecoveryDecision.PREPARE_PREVIEW,
            PrintJobStatePolicy.recovery(PrintJobLifecycleState.BLOCKED),
        )
        assertEquals(
            PrintJobRecoveryDecision.FAIL_UNKNOWN_PARTIAL_OUTPUT,
            PrintJobStatePolicy.recovery(PrintJobLifecycleState.STARTED),
        )
    }

    @Test
    fun terminalTransitionRequiresAcceptanceAndExpectedFinalState() {
        val confirmed = PrintJobStatePolicy.evaluateTerminal(
            command = PrintJobTerminalCommand.COMPLETE,
            transitionAccepted = true,
            observedState = PrintJobLifecycleState.COMPLETED,
        )
        assertTrue(confirmed.requestedTransitionConfirmed)
        assertFalse(confirmed.shouldFallbackToFailure)

        val rejected = PrintJobStatePolicy.evaluateTerminal(
            command = PrintJobTerminalCommand.COMPLETE,
            transitionAccepted = false,
            observedState = PrintJobLifecycleState.STARTED,
        )
        assertFalse(rejected.requestedTransitionConfirmed)
        assertTrue(rejected.shouldFallbackToFailure)
    }

    @Test
    fun observedTerminalMismatchDoesNotAttemptAnotherTransition() {
        val evaluation = PrintJobStatePolicy.evaluateTerminal(
            command = PrintJobTerminalCommand.COMPLETE,
            transitionAccepted = false,
            observedState = PrintJobLifecycleState.CANCELLED,
        )

        assertFalse(evaluation.requestedTransitionConfirmed)
        assertFalse(evaluation.shouldFallbackToFailure)
        assertEquals(PrintJobLifecycleState.CANCELLED, evaluation.actualState)
    }
}
