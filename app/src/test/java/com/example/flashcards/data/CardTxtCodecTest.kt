package com.example.flashcards.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTxtCodecTest {
    @Test fun roundTripsCyrillicAndQuotedDelimiters() {
        val original = listOf(CardTxtCodec.TxtCard("путешествие; поездка", "travel", "Travel broadens your mind."))
        val decoded = CardTxtCodec.decode(CardTxtCodec.encode(original))
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertEquals(original, decoded.cards)
    }

    @Test fun acceptsHeaderlessRowsAndSpacesBeforeQuotedFields() {
        val decoded = CardTxtCodec.decode("\"путешествие\"; \"travel\"; \"Travel.\"\r\n")
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertEquals("travel", decoded.cards.single().englishWord)
    }

    @Test fun supportsEscapedQuotesAndMultilineExamples() {
        val decoded = CardTxtCodec.decode("\"слово\";\"word\";\"He said \"\"hello\"\".\nSecond line.\"")
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertTrue(decoded.cards.single().example.contains("\"hello\""))
    }

    @Test fun rejectsUnclosedQuote() {
        val decoded = CardTxtCodec.decode("\"слово;word;example")
        assertTrue(decoded.errors.any { it.contains("не закрыта кавычка") })
        assertTrue(decoded.cards.isEmpty())
    }

    @Test fun rejectsUnexpectedQuoteInUnquotedField() {
        val decoded = CardTxtCodec.decode("сло\"во;word;example")
        assertTrue(decoded.errors.any { it.contains("кавычка внутри") })
    }

    @Test fun rejectsMissingRequiredFieldsAndWrongColumnCount() {
        val decoded = CardTxtCodec.decode("русский;;пример\nслово;word")
        assertEquals(2, decoded.errors.size)
    }

    @Test fun rejectsEmptyFile() {
        assertTrue(CardTxtCodec.decode("\uFEFF  \r\n").errors.isNotEmpty())
    }
}
