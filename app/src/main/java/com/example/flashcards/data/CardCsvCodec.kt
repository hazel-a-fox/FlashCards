package com.example.flashcards.data

/** CSV codec for the app's three-column card format: English, Russian, Example. */
object CardCsvCodec {
    data class CsvCard(val englishWord: String, val russianTranslation: String, val example: String)
    data class ImportResult(val cards: List<CsvCard>, val errors: List<String>)

    fun encode(cards: List<CsvCard>): String = buildString {
        append("English word,Russian translation,Example\r\n")
        cards.forEach { card ->
            appendCell(card.englishWord); append(',')
            appendCell(card.russianTranslation); append(',')
            appendCell(card.example); append("\r\n")
        }
    }

    fun decode(csv: String): ImportResult {
        val rows = try {
            parseRows(csv.removePrefix("\uFEFF"))
        } catch (e: IllegalArgumentException) {
            return ImportResult(emptyList(), listOf(e.message ?: "Некорректный формат CSV."))
        }
        if (rows.isEmpty()) return ImportResult(emptyList(), listOf("CSV-файл пуст."))
        val start = if (rows.first().firstOrNull()?.trim()?.equals("english word", true) == true) 1 else 0
        val cards = mutableListOf<CsvCard>()
        val errors = mutableListOf<String>()
        rows.drop(start).forEachIndexed { index, row ->
            if (row.all { it.isBlank() }) return@forEachIndexed
            if (row.size != 3) {
                errors += "Строка ${index + start + 1}: ожидалось 3 поля, найдено ${row.size}."
            } else if (row[0].isBlank() || row[1].isBlank()) {
                errors += "Строка ${index + start + 1}: английское слово и перевод обязательны."
            } else {
                cards += CsvCard(row[0].trim(), row[1].trim(), row[2].trim())
            }
        }
        if (cards.isEmpty() && errors.isEmpty()) errors += "В CSV-файле нет карточек."
        return ImportResult(cards, errors)
    }

    private fun StringBuilder.appendCell(value: String) {
        val escaped = value.replace("\"", "\"\"")
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) append('"').append(escaped).append('"')
        else append(escaped)
    }

    private fun parseRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var closedQuote = false
        var cellStarted = false
        var line = 1
        var i = 0

        fun finishCell() {
            row += cell.toString()
            cell.clear()
            quoted = false
            closedQuote = false
            cellStarted = false
        }
        fun finishRow() {
            finishCell()
            if (row.any { it.isNotBlank() }) rows += row
            row = mutableListOf()
        }

        while (i < input.length) {
            val c = input[i]
            when {
                quoted && c == '"' && i + 1 < input.length && input[i + 1] == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> { quoted = false; closedQuote = true }
                quoted -> {
                    cell.append(c)
                    if (c == '\n') line++ else if (c == '\r' && (i + 1 >= input.length || input[i + 1] != '\n')) line++
                }
                c == ',' -> finishCell()
                c == '\n' || c == '\r' -> {
                    finishRow()
                    if (c == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    line++
                }
                closedQuote && !c.isWhitespace() -> throw IllegalArgumentException("Строка $line: после закрывающей кавычки ожидался разделитель или конец строки.")
                closedQuote -> Unit
                c == '"' && !cellStarted && cell.toString().isBlank() -> { cell.clear(); quoted = true; cellStarted = true }
                c == '"' -> throw IllegalArgumentException("Строка $line: кавычка внутри некавыченного поля.")
                else -> { cell.append(c); if (!c.isWhitespace()) cellStarted = true }
            }
            i++
        }
        if (quoted) throw IllegalArgumentException("Строка $line: не закрыта кавычка.")
        if (cell.isNotEmpty() || row.isNotEmpty() || closedQuote) finishRow()
        return rows
    }
}
