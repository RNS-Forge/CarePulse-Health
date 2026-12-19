package com.meditrack.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.meditrack.app.data.local.dao.AuthAccountDao
import com.meditrack.app.data.local.dao.ChatDao
import com.meditrack.app.data.local.dao.DoseLogDao
import com.meditrack.app.data.local.dao.MedicineDao
import com.meditrack.app.data.local.dao.UserDao
import com.meditrack.app.data.local.entity.AuthAccountEntity
import com.meditrack.app.data.local.entity.ChatMessageEntity
import com.meditrack.app.data.local.entity.ChatSessionEntity
import com.meditrack.app.data.local.entity.DoseLogEntity
import com.meditrack.app.data.local.entity.MedicineEntity
import com.meditrack.app.data.local.entity.UserEntity

@Database(
    entities = [
        MedicineEntity::class,
        DoseLogEntity::class,
        UserEntity::class,
        AuthAccountEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class MediTrackDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun userDao(): UserDao
    abstract fun authAccountDao(): AuthAccountDao
    abstract fun chatDao(): ChatDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_medicines_isActive ON medicines(isActive)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_logs_scheduledTime ON dose_logs(scheduledTime)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_logs_status ON dose_logs(status)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_dose_logs_medicineId_scheduledTime ON dose_logs(medicineId, scheduledTime)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN ownerEmail TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS auth_accounts (
                        email TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        passwordHash TEXT NOT NULL,
                        isVerified INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        ownerEmail TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        isUser INTEGER NOT NULL,
                        sourcesJson TEXT NOT NULL,
                        actionSummary TEXT,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(sessionId) REFERENCES chat_sessions(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_sessionId ON chat_messages(sessionId)")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN alarmTone TEXT NOT NULL DEFAULT 'carepulse_chime'")
            }
        }
    }
}
