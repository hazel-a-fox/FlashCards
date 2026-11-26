package com.example.flashcards.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.flashcards.data.DeckEntity
import com.example.flashcards.data.FlashCardEntity
import com.example.flashcards.data.FlashCardsDao
import com.example.flashcards.data.Fsrs6
import com.example.flashcards.data.ReviewStateEntity
import com.example.flashcards.data.ReviewHistoryEntity
import com.example.flashcards.data.ImportedCardRecord
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlashCardsViewModel(private val dao: FlashCardsDao) : ViewModel() {
    private val dueRefresh = MutableStateFlow(0)
    fun daoForBackup(): FlashCardsDao = dao
    fun refreshAfterRestore() { dueRefresh.value = dueRefresh.value + 1 }
    val decks = dao.observeDecks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun createDeck(name: String): DeckEntity {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Укажите название колоды" }
        val id = dao.insertDeck(DeckEntity(name = clean))
        return dao.getDeck(id) ?: error("Не удалось открыть созданную колоду")
    }

    suspend fun getDeck(deckId: Long): DeckEntity? = dao.getDeck(deckId)

    suspend fun importTxtDeck(name: String, cards: List<ImportedCardRecord>): Long {
        require(name.isNotBlank()) { "Укажите название колоды" }
        require(cards.isNotEmpty()) { "В файле нет карточек" }
        return dao.createDeckWithCards(name.trim(), cards)
    }

    fun renameDeck(deckId: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) viewModelScope.launch { dao.renameDeck(deckId, clean) }
    }

    fun deleteDeck(deckId: Long) = viewModelScope.launch { dao.deleteDeck(deckId) }
    fun observeCards(deckId: Long) = dao.observeCards(deckId)
    fun searchCards(deckId: Long, query: String) = dao.searchCards(deckId, query)
    fun addCard(deckId: Long, english: String, russian: String, example: String) {
        if (english.isNotBlank() && russian.isNotBlank()) viewModelScope.launch {
            dao.insertCard(FlashCardEntity(deckId = deckId, englishWord = english.trim(), russianTranslation = russian.trim(), example = example.trim()))
        }
    }

    suspend fun addImportedCards(deckId: Long, cards: List<ImportedCardRecord>): Int {
        return dao.addImportedCardsToDeck(deckId, cards)
    }
    fun updateCard(cardId: Long, english: String, russian: String, example: String) {
        if (english.isNotBlank() && russian.isNotBlank()) viewModelScope.launch {
            dao.updateCard(cardId, english.trim(), russian.trim(), example.trim())
        }
    }
    fun deleteCard(cardId: Long) = viewModelScope.launch { dao.deleteCard(cardId) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun dueCards() = dueRefresh.flatMapLatest {
        flow {
            emit(dao.observeDueCards(System.currentTimeMillis()).first())
            while (true) {
                delay(30_000)
                emit(dao.observeDueCards(System.currentTimeMillis()).first())
            }
        }
    }

    fun nextDueAt(deckId: Long) = dao.observeDeckNextDueAt(deckId)
    fun newCardCount(deckId: Long) = dao.observeNewCardCount(deckId)
    suspend fun dueCardsForDeckSnapshot(deckId: Long): List<com.example.flashcards.data.DueCardRow> =
        dao.getDueCardsForDeck(deckId, System.currentTimeMillis())

    fun submitIntervalAnswer(cardId: Long, isCorrect: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val previous = dao.getReviewState(cardId)
            // FSRS-6 is a whole-calendar-day scheduler. Sub-day retry timing is
            // handled by the learning step below, not by fractional FSRS elapsed days.
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
            val elapsed = previous?.lastReviewedAt?.let { last ->
                val lastDay = Instant.ofEpochMilli(last).atZone(zone).toLocalDate().toEpochDay()
                (today - lastDay).coerceAtLeast(0L).toDouble()
            } ?: 0.0
            val rating = if (isCorrect) 3 else 1
            val oldMemory = previous?.takeIf { it.stability > 0.0 && it.difficulty > 0.0 }
                ?.let { Fsrs6.Memory(it.stability, it.difficulty) }
            val result = Fsrs6.review(oldMemory, elapsed, rating)
            val intervalMillis = if (!isCorrect) TimeUnit.MINUTES.toMillis(10)
                else result.intervalDays.toLong() * TimeUnit.DAYS.toMillis(1)
            val wasInReview = previous?.fsrsState == "REVIEW"
            val nextState = when {
                !isCorrect && wasInReview -> "RELEARNING"
                !isCorrect -> "LEARNING"
                else -> "REVIEW"
            }
            dao.recordReview(
                ReviewStateEntity(
                    cardId = cardId,
                    dueAt = now + intervalMillis,
                    lastReviewedAt = now,
                    successfulCount = (previous?.successfulCount ?: 0) + if (isCorrect) 1 else 0,
                    errorCount = (previous?.errorCount ?: 0) + if (isCorrect) 0 else 1,
                    fsrsState = nextState,
                    stability = result.memory.stability,
                    difficulty = result.memory.difficulty,
                    // A lapse is counted only when a mature review card is forgotten.
                    lapses = (previous?.lapses ?: 0) + if (!isCorrect && wasInReview) 1 else 0
                ),
                ReviewHistoryEntity(
                    cardId = cardId, reviewedAt = now, rating = rating, elapsedDays = elapsed,
                    stability = result.memory.stability, difficulty = result.memory.difficulty,
                    retrievability = result.retrievability
                )
            )
            dueRefresh.value = dueRefresh.value + 1
        }
    }
}

class FlashCardsViewModelFactory(private val dao: FlashCardsDao) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FlashCardsViewModel::class.java)) return FlashCardsViewModel(dao) as T
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
