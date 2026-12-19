package ir.kuchik.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [JobEntity::class, PresetEntity::class], version = 2, exportSchema = true)
abstract class KuchikDatabase : RoomDatabase() {

    abstract fun jobs(): JobDao

    abstract fun presets(): PresetDao

    companion object {
        fun create(context: Context): KuchikDatabase =
            Room.databaseBuilder(context, KuchikDatabase::class.java, "kuchik.db")
                .addMigrations(*KuchikMigrations.ALL)
                // Upgrades are protected by real migrations above. Only a *downgrade*
                // (an older APK meeting a newer database) rebuilds, where nothing
                // sensible could be preserved anyway.
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
    }
}
