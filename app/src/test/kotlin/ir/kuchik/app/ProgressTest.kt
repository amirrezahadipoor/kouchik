package ir.kuchik.app

import android.net.Uri
import ir.kuchik.core.data.Progress
import ir.kuchik.core.data.isActive
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.Params
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Progress was the least trustworthy number in the app: the result screen showed a
 * bar frozen at 50 % no matter what was happening. These tests pin the arithmetic
 * that all three screens now share.
 */
class ProgressTest {

    private fun job(id: Long, state: JobState) = Job(
        id = id,
        uri = Uri.parse("content://test/$id"),
        params = Params.Image(),
        state = state,
    )

    @Test
    fun `no active jobs means zero and nothing to wait for`() {
        val jobs = listOf(
            job(1, JobState.Done(Uri.parse("content://out/1"), 100, 50, 10)),
            job(2, JobState.Failed(ir.kuchik.core.model.Reason.UNKNOWN)),
        )
        assertEquals(0, Progress.activeCount(jobs))
        assertEquals(0f, Progress.overall(jobs, emptyMap()), 0.0001f)
    }

    @Test
    fun `a single running job reports the encoder figure`() {
        val jobs = listOf(job(1, JobState.Running(0.2f)))
        assertEquals(0.2f, Progress.overall(jobs, mapOf(1L to 0.42f)), 0.0001f)
    }

    @Test
    fun `the live map wins over the last database value`() {
        val jobs = listOf(job(1, JobState.Running(0.2f)))
        assertEquals(0.9f, Progress.fractionOf(jobs.first(), mapOf(1L to 0.9f)), 0.0001f)
    }

    @Test
    fun `two jobs average instead of jumping`() {
        val jobs = listOf(job(1, JobState.Running(0.5f)), job(2, JobState.Running(0.5f)))
        assertEquals(0.75f, Progress.overall(jobs, mapOf(1L to 0.5f, 2L to 1f)), 0.0001f)
    }

    @Test
    fun `a queued job counts as started but at zero`() {
        val jobs = listOf(job(1, JobState.Queued))
        assertEquals(1, Progress.activeCount(jobs))
        assertEquals(0f, Progress.overall(jobs, emptyMap()), 0.0001f)
    }

    @Test
    fun `progress never leaves zero to one`() {
        val jobs = listOf(job(1, JobState.Running(0.5f)))
        assertTrue(Progress.overall(jobs, mapOf(1L to 4.2f)) <= 1f)
        assertTrue(Progress.overall(jobs, mapOf(1L to -3f)) >= 0f)
    }

    @Test
    fun `finished work is not waited for`() {
        assertFalse(
            job(1, JobState.Done(Uri.parse("content://out/1"), 10, 5, 1)).isActive,
        )
        assertTrue(job(2, JobState.Running(0.1f)).isActive)
    }
}
