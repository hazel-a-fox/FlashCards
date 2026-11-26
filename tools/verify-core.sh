#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cat > "$TMP/CoreSmokeTest.kt" <<'KOTLIN'
import com.example.flashcards.data.CardTxtCodec
import com.example.flashcards.data.CardCsvCodec
import com.example.flashcards.data.Fsrs6

fun main() {
    val source = "\"Русский\"; \"Английский\"; \"Употребление\"\r\n\"путешествие; поездка\";\"travel\";\"He said \"\"hello\"\".\nSecond line.\"\r\n"
    val decoded = CardTxtCodec.decode(source)
    check(decoded.errors.isEmpty()) { decoded.errors }
    check(decoded.cards.single().russianTranslation == "путешествие; поездка")
    check(decoded.cards.single().example.contains("\nSecond line."))
    check(CardTxtCodec.decode(CardTxtCodec.encode(decoded.cards)).cards == decoded.cards)
    check(CardTxtCodec.decode("\"слово;word;example").errors.isNotEmpty())
    check(CardTxtCodec.decode("сло\"во;word;example").errors.isNotEmpty())
    val csv = CardCsvCodec.decode(CardCsvCodec.encode(listOf(CardCsvCodec.CsvCard("travel", "путешествие", "Travel."))))
    check(csv.errors.isEmpty() && csv.cards.size == 1)
    check(CardCsvCodec.decode("\"travel,путешествие,пример").errors.isNotEmpty())
    check(CardCsvCodec.decode("tra\"vel,путешествие,пример").errors.isNotEmpty())
    val first = Fsrs6.review(null, 0.0, 3)
    check(first.memory.stability == 2.3065)
    val next = Fsrs6.review(first.memory, 3.0, 3)
    check(kotlin.math.abs(next.retrievability - 0.8809479557659419) < 1e-12)
    check(kotlin.math.abs(next.memory.stability - 13.826903694354572) < 1e-10)
    check(next.intervalDays == 14.0)
    val sameDayAgain = Fsrs6.review(first.memory, 0.0, 1)
    check(kotlin.math.abs(sameDayAgain.memory.stability - 0.7750839828558982) < 1e-12)
    val lapse = Fsrs6.review(Fsrs6.Memory(2.3065, 2.118103970459015), 3.0, 1)
    check(kotlin.math.abs(lapse.memory.stability - 0.6368506992409603) < 1e-12)
    val cappedLapse = Fsrs6.review(Fsrs6.Memory(0.2, 1.0), 365.0, 1)
    check(kotlin.math.abs(cappedLapse.memory.stability - 0.19034559986687016) < 1e-12)
    println("PASS: TXT codec, CSV codec and FSRS-6 reference formula checks")
}
KOTLIN
kotlinc \
  "$ROOT/app/src/main/java/com/example/flashcards/data/CardTxtCodec.kt" \
  "$ROOT/app/src/main/java/com/example/flashcards/data/CardCsvCodec.kt" \
  "$ROOT/app/src/main/java/com/example/flashcards/data/Fsrs6.kt" \
  "$TMP/CoreSmokeTest.kt" -include-runtime -d "$TMP/core-checks.jar"
java -jar "$TMP/core-checks.jar"
