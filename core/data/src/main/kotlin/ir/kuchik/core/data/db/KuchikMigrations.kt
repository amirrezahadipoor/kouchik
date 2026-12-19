package ir.kuchik.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Every schema change must arrive with a real migration here.
 *
 * The DDL below is copied verbatim from the exported schemas in
 * `core/data/schemas/ir.kuchik.core.data.db.KuchikDatabase/` — those files are the
 * contract Room validates against, so a migration written from them cannot drift.
 *
 * Adding a version without a migration is a build-time thought you will regret at
 * runtime: `KuchikDatabase.create` deliberately does **not** fall back to a
 * destructive upgrade, so the failure is loud in development instead of silent
 * data loss in the field. Downgrades (an older APK on top of a newer database)
 * still fall back to a rebuild, because there is nothing sensible to preserve.
 */
object KuchikMigrations {

    /** v1 shipped a single `jobs` table; v2 adds custom presets. */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // jobs is byte-identical between v1 and v2 (verified against both schemas).
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `presets` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`imageJson` TEXT, " +
                    "`videoJson` TEXT, " +
                    "`createdAt` INTEGER NOT NULL" +
                    ")",
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
