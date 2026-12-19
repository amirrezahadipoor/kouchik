package ir.kuchik.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import ir.kuchik.core.model.SpaceStats
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {

    @Insert
    suspend fun insert(job: JobEntity): Long

    @Upsert
    suspend fun upsert(jobs: List<JobEntity>)

    @Query("SELECT * FROM jobs ORDER BY priority DESC, createdAt ASC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE state = :state ORDER BY priority DESC, createdAt ASC")
    suspend fun byState(state: String): List<JobEntity>

    @Query("SELECT * FROM jobs WHERE state = 'QUEUED' ORDER BY priority DESC, createdAt ASC")
    suspend fun queued(): List<JobEntity>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun find(id: Long): JobEntity?

    @Query("UPDATE jobs SET state = 'QUEUED', progress = 0 WHERE state = 'RUNNING'")
    suspend fun requeueStale()

    @Query("UPDATE jobs SET state = :state, progress = :progress WHERE id = :id")
    suspend fun updateProgress(id: Long, state: String, progress: Float)

    @Query("UPDATE jobs SET uri = :uri WHERE id = :id")
    suspend fun updateUri(id: Long, uri: String)

    @Query("SELECT uri FROM jobs WHERE state IN ('QUEUED', 'RUNNING')")
    suspend fun liveUris(): List<String>

    @Query("DELETE FROM jobs WHERE state = 'DONE' AND createdAt < :before")
    suspend fun purgeDone(before: Long)

    @Query("SELECT SUM(before - after) FROM jobs WHERE state = 'DONE'")
    fun observeTotalSaved(): Flow<Long?>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(before), 0) AS beforeBytes, COALESCE(SUM(after), 0) AS afterBytes FROM jobs WHERE state = 'DONE'")
    fun observeStats(): Flow<SpaceStats>
}
