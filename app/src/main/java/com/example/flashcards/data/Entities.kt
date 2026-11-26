package com.example.flashcards.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "decks")
data class DeckEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "flash_cards", foreignKeys = [ForeignKey(entity = DeckEntity::class, parentColumns = ["id"], childColumns = ["deckId"], onDelete = ForeignKey.CASCADE)], indices = [Index("deckId")])
data class FlashCardEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val deckId: Long, val englishWord: String, val russianTranslation: String, val example: String, val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "review_states", foreignKeys = [ForeignKey(entity = FlashCardEntity::class, parentColumns = ["id"], childColumns = ["cardId"], onDelete = ForeignKey.CASCADE)], indices = [Index("cardId", unique = true), Index("dueAt")])
data class ReviewStateEntity(
    @PrimaryKey val cardId: Long,
    val dueAt: Long? = null,
    val lastReviewedAt: Long? = null,
    val successfulCount: Int = 0,
    val errorCount: Int = 0,
    val fsrsState: String = "NEW",
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val lapses: Int = 0,
    val fsrsData: String? = null
)

@Entity(
    tableName = "review_history",
    foreignKeys = [ForeignKey(entity = FlashCardEntity::class, parentColumns = ["id"], childColumns = ["cardId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("cardId"), Index("reviewedAt")]
)
data class ReviewHistoryEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val cardId: Long, val reviewedAt: Long, val rating: Int, val elapsedDays: Double, val stability: Double, val difficulty: Double, val retrievability: Double)
