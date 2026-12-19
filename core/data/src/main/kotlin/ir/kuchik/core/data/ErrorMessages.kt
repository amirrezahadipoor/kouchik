package ir.kuchik.core.data

import androidx.annotation.StringRes
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.ResultSummary

@StringRes
fun Reason.messageRes(): Int = when (this) {
    Reason.NO_SPACE -> R.string.reason_no_space
    Reason.CORRUPT_FILE -> R.string.reason_corrupt
    Reason.UNSUPPORTED_CODEC -> R.string.reason_unsupported
    Reason.LOW_MEMORY -> R.string.reason_low_memory
    Reason.CANCELLED -> R.string.reason_cancelled
    Reason.THERMAL -> R.string.reason_thermal
    Reason.NO_ACCESS -> R.string.reason_no_access
    Reason.UNKNOWN -> R.string.reason_unknown
    Reason.ALREADY_OPTIMAL -> R.string.reason_already_optimal
    Reason.NOT_SMALLER -> R.string.reason_not_smaller
    Reason.ANIMATED -> R.string.reason_animated
}

fun Reason.suggestSafer(): Boolean =
    this == Reason.LOW_MEMORY || this == Reason.UNSUPPORTED_CODEC || this == Reason.UNKNOWN

fun List<Job>.summary(): ResultSummary {
    val done = mapNotNull { it.state as? JobState.Done }
    return ResultSummary(
        count = done.size,
        failures = count { it.state is JobState.Failed },
        kept = count { it.state is JobState.Skipped },
        beforeBytes = done.sumOf { it.before },
        afterBytes = done.sumOf { it.after },
        durationMs = done.sumOf { it.ms },
    )
}
