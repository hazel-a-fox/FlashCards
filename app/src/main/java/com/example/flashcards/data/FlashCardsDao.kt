package com.example.flashcards.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class ImportedCardRecord(val englishWord: String, val russianTranslation: String, val example: String)

data class BackupSnapshot(val decks: List<DeckEntity>, val cards: List<FlashCardEntity>, val reviewStates: List<ReviewStateEntity>, val reviewHistory: List<ReviewHistoryEntity>)

data class DueCardRow(val id: Long, val deckId: Long, val englishWord: String, val russianTranslation: String, val example: String, val deckName: String, val dueAt: Long?)

@Dao
interface FlashCardsDao {
    @Query("SELECT * FROM decks ORDER BY createdAt DESC") fun observeDecks(): Flow<List<DeckEntity>>
    @Query("SELECT * FROM decks WHERE id = :deckId") suspend fun getDeck(deckId: Long): DeckEntity?
    @Insert suspend fun insertDeck(deck: DeckEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertDecks(items: List<DeckEntity>)
    @Query("UPDATE decks SET name = :name WHERE id = :deckId") suspend fun renameDeck(deckId: Long, name: String)
    @Query("DELETE FROM decks WHERE id = :deckId") suspend fun deleteDeck(deckId: Long)
    @Query("SELECT * FROM flash_cards WHERE deckId = :deckId ORDER BY createdAt, id") fun observeCards(deckId: Long): Flow<List<FlashCardEntity>>
    @Query("SELECT * FROM flash_cards WHERE deckId = :deckId AND (englishWord LIKE '%' || :query || '%' COLLATE NOCASE OR russianTranslation LIKE '%' || :query || '%' COLLATE NOCASE) ORDER BY createdAt, id") fun searchCards(deckId: Long, query: String): Flow<List<FlashCardEntity>>
    @Query("SELECT COUNT(*) FROM flash_cards WHERE deckId = :deckId") fun observeCardCount(deckId: Long): Flow<Int>
    @Query("SELECT MIN(rs.dueAt) FROM flash_cards c INNER JOIN review_states rs ON rs.cardId = c.id WHERE c.deckId = :deckId") fun observeDeckNextDueAt(deckId: Long): Flow<Long?>
    @Query("SELECT COUNT(*) FROM flash_cards c LEFT JOIN review_states rs ON rs.cardId = c.id WHERE c.deckId = :deckId AND rs.cardId IS NULL") fun observeNewCardCount(deckId: Long): Flow<Int>
    @Insert suspend fun insertCard(card: FlashCardEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCards(items: List<FlashCardEntity>)
    @Query("UPDATE flash_cards SET englishWord = :english, russianTranslation = :russian, example = :example WHERE id = :cardId") suspend fun updateCard(cardId: Long, english: String, russian: String, example: String)
    @Query("DELETE FROM flash_cards WHERE id = :cardId") suspend fun deleteCard(cardId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveReviewState(state: ReviewStateEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertReviewStates(items: List<ReviewStateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertReviewHistories(items: List<ReviewHistoryEntity>)
    @Query("SELECT * FROM review_states WHERE cardId = :cardId") suspend fun getReviewState(cardId: Long): ReviewStateEntity?
    @Insert suspend fun insertReviewHistory(item: ReviewHistoryEntity)
    @Transaction
    suspend fun recordReview(state: ReviewStateEntity, history: ReviewHistoryEntity) {
        saveReviewState(state)
        insertReviewHistory(history)
    }
    @Query("SELECT c.id, c.deckId, c.englishWord, c.russianTranslation, c.example, d.name AS deckName, rs.dueAt AS dueAt FROM flash_cards c INNER JOIN decks d ON d.id = c.deckId LEFT JOIN review_states rs ON rs.cardId = c.id WHERE rs.cardId IS NULL OR (rs.dueAt IS NOT NULL AND rs.dueAt <= :now) ORDER BY COALESCE(rs.dueAt, 0), c.createdAt")
    fun observeDueCards(now: Long): Flow<List<DueCardRow>>
    @Query("SELECT c.id, c.deckId, c.englishWord, c.russianTranslation, c.example, d.name AS deckName, rs.dueAt AS dueAt FROM flash_cards c INNER JOIN decks d ON d.id = c.deckId LEFT JOIN review_states rs ON rs.cardId = c.id WHERE c.deckId = :deckId AND (rs.cardId IS NULL OR (rs.dueAt IS NOT NULL AND rs.dueAt <= :now)) ORDER BY COALESCE(rs.dueAt, 0), c.createdAt, c.id")
    suspend fun getDueCardsForDeck(deckId: Long, now: Long): List<DueCardRow>
    @Query("SELECT COUNT(*) FROM flash_cards c LEFT JOIN review_states rs ON rs.cardId = c.id WHERE rs.cardId IS NULL OR (rs.dueAt IS NOT NULL AND rs.dueAt <= :now)")
    fun observeDueCount(now: Long): Flow<Int>
    @Query("SELECT * FROM flash_cards WHERE id = :cardId") suspend fun getCard(cardId: Long): FlashCardEntity?
    @Query("SELECT * FROM decks") suspend fun allDecks(): List<DeckEntity>
    @Query("SELECT * FROM flash_cards") suspend fun allCards(): List<FlashCardEntity>
    @Query("SELECT * FROM review_states") suspend fun allReviewStates(): List<ReviewStateEntity>
    @Query("SELECT * FROM review_history ORDER BY reviewedAt") suspend fun allReviewHistory(): List<ReviewHistoryEntity>
    @Transaction
    suspend fun readBackupSnapshot(): BackupSnapshot = BackupSnapshot(allDecks(), allCards(), allReviewStates(), allReviewHistory())
    @Query("DELETE FROM review_history") suspend fun clearReviewHistory()
    @Query("DELETE FROM review_states") suspend fun clearReviewStates()
    @Query("DELETE FROM flash_cards") suspend fun clearCards()
    @Query("DELETE FROM decks") suspend fun clearDecks()
    @Transaction suspend fun restoreSnapshot(decks: List<DeckEntity>, cards: List<FlashCardEntity>, states: List<ReviewStateEntity>, history: List<ReviewHistoryEntity>) {
        clearReviewHistory(); clearReviewStates(); clearCards(); clearDecks()
        if (decks.isNotEmpty()) insertDecks(decks)
        if (cards.isNotEmpty()) insertCards(cards)
        if (states.isNotEmpty()) insertReviewStates(states)
        if (history.isNotEmpty()) insertReviewHistories(history)
    }
    @Transaction suspend fun createDeckWithName(name: String): Long = insertDeck(DeckEntity(name = name.trim()))
    @Transaction
    suspend fun createDeckWithCards(name: String, importedCards: List<ImportedCardRecord>): Long {
        require(name.isNotBlank()) { "Укажите название колоды" }
        require(importedCards.isNotEmpty()) { "В файле нет карточек" }
        require(importedCards.all { it.englishWord.isNotBlank() && it.russianTranslation.isNotBlank() }) {
            "У каждой карточки должны быть английское слово и русский перевод"
        }
        val deckId = insertDeck(DeckEntity(name = name.trim()))
        insertCards(importedCards.map { item ->
            FlashCardEntity(deckId = deckId, englishWord = item.englishWord.trim(), russianTranslation = item.russianTranslation.trim(), example = item.example.trim())
        })
        return deckId
    }

    @Transaction
    suspend fun addImportedCardsToDeck(deckId: Long, importedCards: List<ImportedCardRecord>): Int {
        require(getDeck(deckId) != null) { "Колода больше не существует" }
        require(importedCards.isNotEmpty()) { "В файле нет карточек" }
        require(importedCards.all { it.englishWord.isNotBlank() && it.russianTranslation.isNotBlank() }) {
            "У каждой карточки должны быть английское слово и русский перевод"
        }
        insertCards(importedCards.map { item ->
            FlashCardEntity(deckId = deckId, englishWord = item.englishWord.trim(), russianTranslation = item.russianTranslation.trim(), example = item.example.trim())
        })
        return importedCards.size
    }
}
