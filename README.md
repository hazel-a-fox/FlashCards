# FlashCards for Android

Android vocabulary-card app built with Kotlin, Jetpack Compose, Room and Material 3.

## Included in this source snapshot

- Local Room database for decks, cards, FSRS state and review history.
- Deck/card CRUD, rename/delete, deck search on the home screen, and card search by English or Russian text.
- Three card fields: English word, Russian translation, and one or more example sentences.
- Learning mode: translation first; reveal the English word, then reveal the usage example with a separate button. Swipe navigation is supported. A newly created deck enters Learning after its first card is added; a TXT-imported new deck opens Learning immediately.
- Practice mode: typed English answer, automatic case-insensitive checking, correct answer shown after checking; the usage example is revealed separately after the user enters an answer. No self-rating buttons.
- TXT import/export using the agreed semicolon-delimited three-column format in the order Russian, English, Usage. UTF-8, Cyrillic, quoted semicolons, escaped quotes and multiline examples are supported. TXT import on the main screen creates a new deck and inserts its cards in one Room transaction.
- CSV import/export remains available from a deck for compatibility with existing files. Imports into existing decks are validated first and inserted atomically in one database transaction.
- Interval review mode: due and new cards enter the review queue, accessible both from the deck menu and the review dashboard; correct answers are graded Good and wrong answers Again automatically. A wrong answer is returned after a 10-minute relearning step. The example has a separate reveal action after the user enters an answer. The deck remains available at any time.
- Review dashboard: total/new/overdue counts, a list of due cards with their deck names, a dedicated start-review action, and a completion/empty state.
- Deck details show the number of new cards and the nearest scheduled review (or that a review is already due).
- Review sessions keep their starting queue snapshot so a submitted card remains visible until the user advances; the dashboard queue refreshes immediately after each recorded review.
- FSRS-6 memory state (stability, difficulty, retrievability) with the published 21 default weights and corrected same-day/inter-day handling, including the post-lapse cap.
- Review history and Room migrations from database version 1 through 3. Version 3 adds a cascading foreign key so deleting a card or deck also deletes its review-history rows.
- JSON backup/restore for decks, cards, FSRS states (including the reserved FSRS payload), review history and scheduler metadata. Export reads a consistent database snapshot; restore validates identifiers, references, duplicate records, scheduler parameters and numeric values before a single transaction replaces current data. A failed validation leaves the existing database untouched.
- Minimalist UI with a restrained green accent, a simple adaptive launcher icon, persisted Light / Dark / System theme selection, matching dark/light Material 3 color schemes, and an anchored deck popup for Learning, Practice, interval status, and card management.

## Still not verified / not included

- A full Android/Gradle build and APK have **not** been produced in this environment. Android SDK and Gradle are not installed here. The wrapper launcher/JAR are generated automatically by `build-apk.bat` on the Windows computer; they are not prebundled in this source snapshot. See `WINDOWS_BUILD.md` for the exact handoff steps.
- Theme selection is stored locally in Android preferences and is not included in JSON backups.
- FSRS-6 formula regressions now include reference-derived checks for same-day Again, inter-day recall and post-lapse handling. The complete official cross-implementation test-vector suite has not yet been run.
- Automated Android instrumentation tests, Room migration tests on device, and end-to-end tests remain to be run.

## Build

For a non-developer GitHub handoff, follow [`GITHUB_UPLOAD_RU.md`](GITHUB_UPLOAD_RU.md). It explains how to publish the complete project folder with GitHub Desktop and retrieve the APK from Actions without uploading files individually.


Open the folder containing `settings.gradle.kts` in Android Studio (JDK 17+, Android SDK Platform 35). Allow Gradle to sync, then run the `app` configuration on an emulator or Android device. The first build requires internet access to resolve dependencies.

No APK is included because an Android build could not be run in this environment.


## Этап 5 — интервальный алгоритм FSRS-6

Интервальное планирование использует FSRS-6 с 21 опубликованным параметром по умолчанию. Состояние карточки хранит Stability и Difficulty; история повторений записывается отдельно. Для ответа «неверно» приложение применяет оценку Again и короткий учебный шаг 10 минут; для верного ответа — Good и интервал FSRS. Сами колоды остаются доступными независимо от даты следующего повторения.

FSRS-6 рассчитывает прошедшее время в целых календарных днях. Повторения в тот же календарный день обрабатываются отдельной same-day формулой; десятиминутный шаг после ошибки относится к политике обучения приложения, а не к дробному интервалу FSRS-6. Запись нового состояния и строки истории выполняется одной транзакцией Room.

Параметры и формулы сверяются со спецификацией Open Spaced Repetition: https://github.com/open-spaced-repetition/awesome-fsrs/wiki/The-Algorithm. Оптимизация параметров под личную историю пользователя не реализована: приложение использует опубликованные параметры по умолчанию.

## Этап 6 — экран «Повторение»

Обзорная панель показывает новые, ожидающие сегодня и просроченные карточки. Список не блокирует остальные разделы приложения. Сессия повторения использует неизменяемый снимок очереди на момент запуска, поэтому результат ответа и пример остаются видимыми, пока пользователь сам не перейдёт дальше. После записи результата список очереди обновляется.


## Этап 7 — резервное копирование и восстановление

- Экспорт читает колоды, карточки, состояния FSRS и историю внутри одной транзакции Room, чтобы файл отражал согласованный снимок базы.
- JSON сохраняет все поля состояния повторения, включая `fsrsData`, а также версию формата, алгоритм и параметры планировщика.
- Перед импортом полностью разбираются и проверяются структура, версия, параметры FSRS-6, уникальность ID, связи карточек с колодами, связи истории и состояний с карточками, допустимые состояния и числовые значения.
- Только после успешной проверки данные заменяются одной транзакцией Room. Отмена выбора файла или ошибка проверки не запускает замену базы.
- После успешного восстановления экран очереди повторений обновляется немедленно.
- Настройки темы и другие пользовательские предпочтения пока не хранятся отдельно и поэтому не входят в резервную копию.


## Core checks

The TXT codec, CSV codec and selected FSRS-6 reference-formula cases can be smoke-tested without Android Studio if Kotlin/JVM is installed:

- Linux/macOS: `bash tools/verify-core.sh`
- Windows: `tools\verify-core.bat` (requires `kotlinc` and `java` on PATH)

These checks do not replace an Android Gradle build, Room migration test or device test.


## Windows: подготовка Gradle Wrapper

В проект добавлены `prepare-windows.bat` и `build-apk.bat`. После установки Android Studio и Android SDK Platform 35 откройте проект в Android Studio один раз, затем запустите `build-apk.bat`: он подготовит Gradle Wrapper, выполнит unit-тесты и соберёт debug APK. Подробная инструкция — в `WINDOWS_BUILD.md`.

Проверка логики в среде подготовки (`tools/verify-core.sh`) прошла успешно. Полноценная сборка Android и APK не подтверждены.

## Сборка APK через GitHub Actions

В репозитории настроен автоматический сценарий `.github/workflows/android-build.yml`. Он устанавливает JDK 17 и Android SDK 35, запускает модульные тесты, собирает debug APK и публикует APK как артефакт запуска GitHub Actions. Для запуска вручную откройте вкладку **Actions**, выберите **Android build** и нажмите **Run workflow**. После успешного завершения APK можно скачать в разделе **Artifacts** соответствующего запуска.

Сборка также запускается автоматически при push и pull request. APK будет доступен только после успешного выполнения всех шагов.


## Сборка APK на Windows

Распакуйте проект, установите Android Studio и Android SDK Platform 35, затем откройте папку `FlashCards` в Android Studio. После синхронизации запустите `build-apk.bat` — он проверит/создаст Gradle Wrapper, выполнит тесты и соберёт `app-debug.apk`. Подробная инструкция: `WINDOWS_BUILD.md`.
