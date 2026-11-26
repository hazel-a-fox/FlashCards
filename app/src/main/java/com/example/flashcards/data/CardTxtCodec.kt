package com.example.flashcards.data

/** Semicolon-delimited UTF-8 text format: Russian; English; Example. */
object CardTxtCodec {
    data class TxtCard(val russianTranslation: String, val englishWord: String, val example: String)
    data class ImportResult(val cards: List<TxtCard>, val errors: List<String>)

    fun encode(cards: List<TxtCard>): String = buildString {
        append("\"Русский\";\"Английский\";\"Употребление\"\r\n")
        cards.forEach { card ->
            appendCell(card.russianTranslation); append(';')
            appendCell(card.englishWord); append(';')
            appendCell(card.example); append("\r\n")
        }
    }

    fun decode(input: String): ImportResult {
        val rows = try {
            parseRows(input.removePrefix("\uFEFF"))
        } catch (e: IllegalArgumentException) {
            return ImportResult(emptyList(), listOf(e.message ?: "Некорректный формат TXT."))
        }
        if (rows.isEmpty()) return ImportResult(emptyList(), listOf("Файл пуст: карточки не найдены."))
        val hasHeader = rows.first().size == 3 &&
            rows.first()[0].trim().equals("Русский", true) &&
            rows.first()[1].trim().equals("Английский", true)
        val start = if (hasHeader) 1 else 0
        val cards = mutableListOf<TxtCard>()
        val errors = mutableListOf<String>()
        rows.drop(start).forEachIndexed { index, row ->
            val line = index + start + 1
            if (row.all { it.isBlank() }) return@forEachIndexed
            if (row.size != 3) errors += "Строка $line: ожидалось 3 поля, найдено ${row.size}."
            else if (row[0].isBlank() || row[1].isBlank()) errors += "Строка $line: русский перевод и английское слово обязательны."
            else cards += TxtCard(row[0].trim(), row[1].trim(), row[2].trim())
        }
        if (cards.isEmpty() && errors.isEmpty()) errors += "В файле нет карточек."
        return ImportResult(cards, errors)
    }

    private fun StringBuilder.appendCell(value: String) {
        append('"').append(value.replace("\"", "\"\"")).append('"')
    }

    /** Strict quoted-field parser; supports CRLF and line breaks inside quoted cells. */
    private fun parseRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var closedQuote = false
        var cellStarted = false
        var line = 1
        var rowHasContent = false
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
            rowHasContent = false
        }

        while (i < input.length) {
            val c = input[i]
            when {
                quoted && c == '"' && i + 1 < input.length && input[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                quoted && c == '"' -> {
                    quoted = false
                    closedQuote = true
                }
                quoted -> {
                    cell.append(c)
                    if (c == '\n') line++
                    else if (c == '\r' && (i + 1 >= input.length || input[i + 1] != '\n')) line++
                }
                c == ';' -> {
                    finishCell()
                    rowHasContent = true
                }
                c == '\n' || c == '\r' -> {
                    finishRow()
                    if (c == '\r' && i + 1 < input.length && input[i + 1] == '\n') i++
                    line++
                }
                closedQuote && !c.isWhitespace() -> throw IllegalArgumentException("Строка $line: после закрывающей кавычки ожидался разделитель или конец строки.")
                closedQuote -> Unit
                c == '"' && !cellStarted && cell.toString().isBlank() -> {
                    cell.clear()
                    quoted = true
                    cellStarted = true
                    rowHasContent = true
                }
                c == '"' -> throw IllegalArgumentException("Строка $line: кавычка внутри некавыченного поля.")
                else -> {
                    cell.append(c)
                    if (!c.isWhitespace()) cellStarted = true
                    if (!c.isWhitespace()) rowHasContent = true
                }
            }
            i++
        }
        if (quoted) throw IllegalArgumentException("Строка $line: не закрыта кавычка.")
        if (cell.isNotEmpty() || row.isNotEmpty() || rowHasContent || closedQuote) finishRow()
        return rows
    }
}
