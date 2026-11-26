$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$tmp = Join-Path $env:TEMP 'flashcards-core-checks'
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
$source = @'
import com.example.flashcards.data.CardTxtCodec
import com.example.flashcards.data.CardCsvCodec
import com.example.flashcards.data.Fsrs6

fun main() {
    val txt = CardTxtCodec.decode("\"слово\"; \"word\"; \"Example.\"")
    check(txt.errors.isEmpty() && txt.cards.single().englishWord == "word")
    val csv = CardCsvCodec.decode(CardCsvCodec.encode(listOf(CardCsvCodec.CsvCard("word", "слово", "Example."))))
    check(csv.errors.isEmpty() && csv.cards.size == 1)
    check(CardCsvCodec.decode("\"word,слово,пример").errors.isNotEmpty())
    val result = Fsrs6.review(null, 0.0, 3)
    check(result.memory.stability == 2.3065)
    val next = Fsrs6.review(result.memory, 3.0, 3)
    check(kotlin.math.abs(next.memory.stability - 13.826903694354572) < 1e-10)
    val sameDayAgain = Fsrs6.review(result.memory, 0.0, 1)
    check(kotlin.math.abs(sameDayAgain.memory.stability - 0.7750839828558982) < 1e-12)
    val lapse = Fsrs6.review(Fsrs6.Memory(2.3065, 2.118103970459015), 3.0, 1)
    check(kotlin.math.abs(lapse.memory.stability - 0.6368506992409603) < 1e-12)
    val cappedLapse = Fsrs6.review(Fsrs6.Memory(0.2, 1.0), 365.0, 1)
    check(kotlin.math.abs(cappedLapse.memory.stability - 0.19034559986687016) < 1e-12)
    println("PASS: TXT, CSV and FSRS-6 reference formula checks")
}
'@
$testFile = Join-Path $tmp 'CoreSmokeTest.kt'
$jarFile = Join-Path $tmp 'core-checks.jar'
Set-Content -Path $testFile -Value $source -Encoding utf8
& kotlinc (Join-Path $root 'app/src/main/java/com/example/flashcards/data/CardTxtCodec.kt') (Join-Path $root 'app/src/main/java/com/example/flashcards/data/CardCsvCodec.kt') (Join-Path $root 'app/src/main/java/com/example/flashcards/data/Fsrs6.kt') $testFile -include-runtime -d $jarFile
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java -jar $jarFile
exit $LASTEXITCODE
