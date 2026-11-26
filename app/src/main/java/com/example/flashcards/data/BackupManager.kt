package com.example.flashcards.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Versioned JSON backup. Import is fully parsed and validated before one atomic Room transaction. */
object BackupManager {
    private const val FORMAT = "flashcards-backup"
    private const val VERSION = 1
    private const val EPSILON = 1e-9
    private val validStates = setOf("NEW", "LEARNING", "REVIEW", "RELEARNING")

    suspend fun export(context: Context, uri: Uri, dao: FlashCardsDao) = withContext(Dispatchers.IO) {
        val snapshot = dao.readBackupSnapshot()
        val root = JSONObject().put("format", FORMAT).put("version", VERSION)
        root.put("scheduler", JSONObject().put("algorithm", "FSRS-6").put("desiredRetention", 0.9).put("weights", JSONArray(Fsrs6.defaultWeights.toList())))
        root.put("decks", JSONArray().also { a -> snapshot.decks.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("createdAt", it.createdAt)) } })
        root.put("cards", JSONArray().also { a -> snapshot.cards.forEach { a.put(JSONObject().put("id", it.id).put("deckId", it.deckId).put("english", it.englishWord).put("russian", it.russianTranslation).put("example", it.example).put("createdAt", it.createdAt)) } })
        root.put("reviewStates", JSONArray().also { a -> snapshot.reviewStates.forEach { a.put(JSONObject()
            .put("cardId", it.cardId).put("dueAt", it.dueAt ?: JSONObject.NULL)
            .put("lastReviewedAt", it.lastReviewedAt ?: JSONObject.NULL)
            .put("successfulCount", it.successfulCount).put("errorCount", it.errorCount)
            .put("state", it.fsrsState).put("stability", it.stability).put("difficulty", it.difficulty)
            .put("lapses", it.lapses).put("fsrsData", it.fsrsData ?: JSONObject.NULL)) } })
        root.put("reviewHistory", JSONArray().also { a -> snapshot.reviewHistory.forEach { a.put(JSONObject()
            .put("id", it.id).put("cardId", it.cardId).put("reviewedAt", it.reviewedAt)
            .put("rating", it.rating).put("elapsedDays", it.elapsedDays).put("stability", it.stability)
            .put("difficulty", it.difficulty).put("retrievability", it.retrievability)) } })
        context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(root.toString(2)) }
            ?: error("Не удалось открыть файл для записи")
    }

    suspend fun restore(context: Context, uri: Uri, dao: FlashCardsDao) = withContext(Dispatchers.IO) {
        val source = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("Не удалось открыть файл")
        require(source.isNotBlank()) { "Файл резервной копии пуст" }
        val root = try { JSONObject(source) } catch (e: Exception) { throw IllegalArgumentException("Файл содержит некорректный JSON", e) }
        require(root.getString("format") == FORMAT) { "Это не резервная копия FlashCards" }
        require(root.getInt("version") == VERSION) { "Неподдерживаемая версия резервной копии" }
        validateScheduler(root)

        // Parse every table into memory first. No database writes happen before validation completes.
        val decks = root.getJSONArray("decks").toListOfObjects { DeckEntity(
            id = getLong("id"), name = getString("name"), createdAt = getLong("createdAt")) }
        val cards = root.getJSONArray("cards").toListOfObjects { FlashCardEntity(
            id = getLong("id"), deckId = getLong("deckId"), englishWord = getString("english"),
            russianTranslation = getString("russian"), example = optString("example"), createdAt = getLong("createdAt")) }
        val statesArray = root.optJSONArray("reviewStates") ?: JSONArray()
        val states = statesArray.toListOfObjects { ReviewStateEntity(
            cardId = getLong("cardId"), dueAt = optNullableLong("dueAt"), lastReviewedAt = optNullableLong("lastReviewedAt"),
            successfulCount = optInt("successfulCount"), errorCount = optInt("errorCount"),
            fsrsState = optString("state", "NEW"), stability = optDouble("stability"),
            difficulty = optDouble("difficulty"), lapses = optInt("lapses"), fsrsData = optNullableString("fsrsData")) }
        val historyArray = root.optJSONArray("reviewHistory") ?: JSONArray()
        val history = historyArray.toListOfObjects { ReviewHistoryEntity(
            id = getLong("id"), cardId = getLong("cardId"), reviewedAt = getLong("reviewedAt"),
            rating = getInt("rating"), elapsedDays = getDouble("elapsedDays"), stability = getDouble("stability"),
            difficulty = getDouble("difficulty"), retrievability = getDouble("retrievability")) }
        validateData(decks, cards, states, history)
        dao.restoreSnapshot(decks, cards, states, history)
    }

    private fun validateScheduler(root: JSONObject) {
        val scheduler = root.optJSONObject("scheduler") ?: error("В резервной копии отсутствуют параметры планировщика")
        require(scheduler.optString("algorithm") == "FSRS-6") { "Резервная копия использует другую версию алгоритма" }
        val weights = scheduler.optJSONArray("weights") ?: error("В резервной копии отсутствуют параметры FSRS-6")
        require(weights.length() == Fsrs6.defaultWeights.size && Fsrs6.defaultWeights.indices.all { i ->
            val value = weights.getDouble(i); value.isFinite() && kotlin.math.abs(value - Fsrs6.defaultWeights[i]) < EPSILON
        }) { "Эта версия приложения не поддерживает изменённые параметры FSRS-6" }
        val retention = scheduler.optDouble("desiredRetention", Double.NaN)
        require(retention.isFinite() && kotlin.math.abs(retention - 0.9) < EPSILON) {
            "Эта версия приложения не поддерживает другой целевой процент запоминания"
        }
    }

    private fun validateData(decks: List<DeckEntity>, cards: List<FlashCardEntity>, states: List<ReviewStateEntity>, history: List<ReviewHistoryEntity>) {
        requireUnique(decks.map { it.id }, "ID колод")
        requireUnique(cards.map { it.id }, "ID карточек")
        requireUnique(states.map { it.cardId }, "состояния карточек")
        requireUnique(history.map { it.id }, "ID записей истории")
        require(decks.all { it.id > 0 && it.name.isNotBlank() }) { "В копии есть колода с некорректным ID или пустым названием" }
        val deckIds = decks.map { it.id }.toSet()
        val cardIds = cards.map { it.id }.toSet()
        require(cards.all { it.id > 0 && it.deckId in deckIds && it.englishWord.isNotBlank() && it.russianTranslation.isNotBlank() }) {
            "В копии есть карточка с некорректными данными или без колоды"
        }
        require(states.all { it.cardId in cardIds && it.successfulCount >= 0 && it.errorCount >= 0 && it.lapses >= 0 &&
            it.fsrsState in validStates && it.stability.isFinite() && it.stability >= 0.0 &&
            it.difficulty.isFinite() && it.difficulty >= 0.0 }) { "В копии обнаружено некорректное состояние интервального повторения" }
        require(history.all { it.id > 0 && it.cardId in cardIds && it.rating in 1..4 && it.elapsedDays.isFinite() && it.elapsedDays >= 0.0 &&
            it.stability.isFinite() && it.stability >= 0.0 && it.difficulty.isFinite() && it.difficulty >= 0.0 &&
            it.retrievability.isFinite() && it.retrievability in 0.0..1.0 }) { "В копии обнаружена некорректная запись истории повторений" }
    }

    private fun requireUnique(values: List<Long>, label: String) {
        require(values.toSet().size == values.size) { "В копии повторяются $label" }
    }

    private inline fun <T> JSONArray.toListOfObjects(read: JSONObject.() -> T): List<T> =
        (0 until length()).map { index -> getJSONObject(index).read() }

    private fun JSONObject.optNullableLong(key: String): Long? = if (!has(key) || isNull(key)) null else getLong(key)
    private fun JSONObject.optNullableString(key: String): String? = if (!has(key) || isNull(key)) null else getString(key)
}
