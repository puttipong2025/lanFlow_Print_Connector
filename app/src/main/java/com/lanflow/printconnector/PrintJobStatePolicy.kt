package com.lanflow.printconnector

enum class PrintJobLifecycleState(val isTerminal: Boolean) {
    QUEUED(false),
    STARTED(false),
    BLOCKED(false),
    COMPLETED(true),
    FAILED(true),
    CANCELLED(true),
    UNKNOWN(false),
}

enum class PrintJobAdmissionDecision {
    ACCEPT,
    IGNORE_DUPLICATE,
    REJECT_ADDITIONAL,
}

enum class PrintJobRecoveryDecision {
    PREPARE_PREVIEW,
    FAIL_UNKNOWN_PARTIAL_OUTPUT,
    IGNORE,
}

enum class PrintJobTerminalCommand(val expectedState: PrintJobLifecycleState) {
    COMPLETE(PrintJobLifecycleState.COMPLETED),
    CANCEL(PrintJobLifecycleState.CANCELLED),
    FAIL(PrintJobLifecycleState.FAILED),
}

data class PrintJobTerminalEvaluation(
    val requestedTransitionConfirmed: Boolean,
    val actualState: PrintJobLifecycleState,
    val shouldFallbackToFailure: Boolean,
)

/** Pure policy for decisions that must remain deterministic across service reconnects. */
object PrintJobStatePolicy {
    fun admission(hasActiveJob: Boolean, isSameJob: Boolean): PrintJobAdmissionDecision = when {
        !hasActiveJob -> PrintJobAdmissionDecision.ACCEPT
        isSameJob -> PrintJobAdmissionDecision.IGNORE_DUPLICATE
        else -> PrintJobAdmissionDecision.REJECT_ADDITIONAL
    }

    fun recovery(state: PrintJobLifecycleState): PrintJobRecoveryDecision = when (state) {
        PrintJobLifecycleState.QUEUED,
        PrintJobLifecycleState.BLOCKED,
        -> PrintJobRecoveryDecision.PREPARE_PREVIEW

        PrintJobLifecycleState.STARTED -> PrintJobRecoveryDecision.FAIL_UNKNOWN_PARTIAL_OUTPUT
        PrintJobLifecycleState.COMPLETED,
        PrintJobLifecycleState.FAILED,
        PrintJobLifecycleState.CANCELLED,
        PrintJobLifecycleState.UNKNOWN,
        -> PrintJobRecoveryDecision.IGNORE
    }

    fun evaluateTerminal(
        command: PrintJobTerminalCommand,
        transitionAccepted: Boolean,
        observedState: PrintJobLifecycleState,
    ): PrintJobTerminalEvaluation = PrintJobTerminalEvaluation(
        requestedTransitionConfirmed = transitionAccepted && observedState == command.expectedState,
        actualState = observedState,
        shouldFallbackToFailure = !observedState.isTerminal,
    )
}
