package com.example.flashcards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardCsvCodecTest {
    @Test fun roundTripsCommaQuotesAndMultilineExamples() {
        val original = listOf(CardCsvCodec.CsvCard("travel", "путешествие", "He said, \"hello\".\nThen left."))
        val decoded = CardCsvCodec.decode(CardCsvCodec.encode(original))
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertEquals(original, decoded.cards)
    }

    @Test fun acceptsHeaderlessAndUtf8BomInput() {
        val decoded = CardCsvCodec.decode("\uFEFF\"travel\",\"путешествие\",\"Travel.\"\r\n")
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertEquals("travel", decoded.cards.single().englishWord)
    }

    @Test fun rejectsMalformedQuotesAndMissingColumns() {
        assertTrue(CardCsvCodec.decode("\"travel,путешествие,пример").errors.isNotEmpty())
        assertTrue(CardCsvCodec.decode("tra\"vel,путешествие,пример").errors.isNotEmpty())
        assertEquals(1, CardCsvCodec.decode("travel,путешествие").errors.size)
    }
}
