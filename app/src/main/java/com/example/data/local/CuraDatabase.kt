package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RawMessageEntity::class, OpsItemEntity::class, TeamMemberEntity::class],
    version = 2,
    exportSchema = false
)
abstract class CuraDatabase : RoomDatabase() {
    abstract fun curaDao(): CuraDao

    companion object {
        @Volatile
        private var INSTANCE: CuraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ops_items ADD COLUMN estimatedAmountInr INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS team_members (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        role TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CuraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CuraDatabase::class.java,
                    "cura_ops.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
