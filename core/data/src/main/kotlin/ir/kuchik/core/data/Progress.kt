package ir.kuchik.core.data

import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState

/**
 * One honest answer to "how far along are we?", for every screen that asks.
 *
 * Why this exists: the result screen used to draw a progress bar at a hard-coded
 * 50 % while the file was still being encoded, and the home screen only said
 * "2 files in progress" with no bar at all. Progress is now computed once, from the
 * same two sources the queue itself uses - the database (which the video worker
 * updates) and the live map (which the image encoder pushes) - so no screen can
 * disagree with another.
 */
object Progress {

    /** The fraction of the *active* work that is done, 0..1. */
    fun overall(jobs: List<Job>, live: Map<Long, Float>): Float {
        val active = jobs.filter { it.isActive }
        if (active.isEmpty()) return 0f
        val sum = active.sumOf { job -> fractionOf(job, live).toDouble() }
        return (sum / active.size).toFloat().coerceIn(0f, 1f)
    }

    fun activeCount(jobs: List<Job>): Int = jobs.count { it.isActive }

    /**
     * True while there is something to wait for. A job that is queued counts as
     * active: the user pressed the button and is waiting, even if the worker has
     * not started yet.
     */
    val Job.isActive: Boolean
        get() = state is JobState.Queued || state is JobState.Running

    fun fractionOf(job: Job, live: Map<Long, Float>): Float = when (val state = job.state) {
        is JobState.Running -> (live[job.id] ?: state.p).coerceIn(0f, 1f)
        is JobState.Queued -> 0f
        else -> 1f
    }
}
