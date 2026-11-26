package com.example.flashcards.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DeckEntity::class, FlashCardEntity::class, ReviewStateEntity::class, ReviewHistoryEntity::class], version = 3, exportSchema = true)
abstract class FlashCardsDatabase : RoomDatabase() {
    abstract fun flashCardsDao(): FlashCardsDao
    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE review_states ADD COLUMN stability REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE review_states ADD COLUMN difficulty REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE review_states ADD COLUMN lapses INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS review_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, cardId INTEGER NOT NULL, reviewedAt INTEGER NOT NULL, rating INTEGER NOT NULL, elapsedDays REAL NOT NULL, stability REAL NOT NULL, difficulty REAL NOT NULL, retrievability REAL NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_review_history_cardId ON review_history(cardId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_review_history_reviewedAt ON review_history(reviewedAt)")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add cascading cleanup for history rows when a card/deck is deleted.
                db.execSQL(
                    "CREATE TABLE review_history_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "cardId INTEGER NOT NULL, reviewedAt INTEGER NOT NULL, " +
                        "rating INTEGER NOT NULL, elapsedDays REAL NOT NULL, " +
                        "stability REAL NOT NULL, difficulty REAL NOT NULL, " +
                        "retrievability REAL NOT NULL, " +
                        "FOREIGN KEY(cardId) REFERENCES flash_cards(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO review_history_new (id, cardId, reviewedAt, rating, elapsedDays, stability, difficulty, retrievability) " +
                        "SELECT id, cardId, reviewedAt, rating, elapsedDays, stability, difficulty, retrievability " +
                        "FROM review_history WHERE cardId IN (SELECT id FROM flash_cards)"
                )
                db.execSQL("DROP TABLE review_history")
                db.execSQL("ALTER TABLE review_history_new RENAME TO review_history")
                db.execSQL("CREATE INDEX index_review_history_cardId ON review_history(cardId)")
                db.execSQL("CREATE INDEX index_review_history_reviewedAt ON review_history(reviewedAt)")
            }
        }
        @Volatile private var INSTANCE: FlashCardsDatabase? = null
        fun getInstance(context: Context): FlashCardsDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, FlashCardsDatabase::class.java, "flashcards.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
        }
    }
}
