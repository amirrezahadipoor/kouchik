package ir.kuchik.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val paramsJson: String,
    val state: String,
    val progress: Float = 0f,
    val outUri: String? = null,
    val before: Long = 0,
    val after: Long = 0,
    val ms: Long = 0,
    val reason: String? = null,
    val createdAt: Long,
    val priority: Int = 0,
)
