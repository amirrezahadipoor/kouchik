package ir.kuchik.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val imageJson: String? = null,
    val videoJson: String? = null,
    val createdAt: Long,
)
