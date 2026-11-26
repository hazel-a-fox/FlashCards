# Changelog

## 0.6.8 — FSRS-6 corrections and first-learning flow

- Added a one-click Windows `build-apk.bat` helper that prepares the Gradle Wrapper, runs unit tests and assembles the debug APK.
- Improved Windows preparation to detect the JDK bundled with Android Studio and verify Java 17+.
- Rewrote the Windows build guide as a step-by-step path for a non-developer.

- Corrected FSRS-6 same-day handling: Again now uses the same-day formula rather than the inter-day lapse formula.
- Corrected inter-day stability updates to use the previous difficulty and applied the FSRS-6 post-lapse short-term cap.
- Expanded portable regression checks for same-day Again, inter-day recall, lapse stability and the lapse cap.
- Creating a deck opens its card-management screen; after the first card is added, Learning starts automatically. Importing a TXT file as a new deck opens Learning immediately.
- Added a minimalist adaptive launcher icon and kept the selected deck title in sync after renaming.
- Android Gradle build, hosted GitHub Actions run, APK and device rendering are still not verified.

## 0.6.7 — GitHub handoff preparation

- Added Room migration 2→3 and a cascading foreign key from review history to cards. Deleting a card or deck also deletes its review-history rows; legacy orphan rows are discarded during migration.
- Added a Russian GitHub Desktop handoff guide.
- Kept the GitHub Actions pipeline as the intended hosted APK build path.


## 0.6.6
- Добавлен GitHub Actions workflow для установки Android SDK, запуска unit-тестов и сборки debug APK.
- APK автоматически публикуется как artifact успешного запуска workflow.
- Обновлена версия приложения до 0.6.6.


## 0.3.0 — Этап 5: FSRS-6
- Уточнена реализация FSRS-6 по опубликованной спецификации и 21 параметру по умолчанию.
- FSRS-6 принимает целые календарные дни; повторение в тот же день обрабатывается отдельной формулой.
- Интервалы округляются до целых дней и ограничиваются диапазоном 1–36 500 дней.
- Ошибочный ответ получает отдельный учебный шаг 10 минут; это правило приложения, а не дробный интервал FSRS-6.
- Состояние карточки и запись истории сохраняются одной транзакцией Room.
- Счётчик lapses увеличивается только при ошибке на карточке, уже находящейся в состоянии Review.
- Добавлены формульные регрессионные тесты FSRS-6.

## Этап 6 — экран «Повторение»

- Добавлена обзорная панель очереди с общим количеством карточек, новыми и просроченными карточками.
- Добавлен список карточек, назначенных на текущий момент, с русским переводом, английским словом, названием колоды и статусом.
- Добавлена отдельная кнопка начала сессии повторения; список сессии фиксируется на момент старта, чтобы карточка не исчезала до просмотра результата после ответа.
- После записи ответа очередь обновляется немедленно; также выполняется периодическое обновление времени наступления повторений.
- В карточке колоды показывается число новых карточек и ближайшее запланированное повторение либо сообщение о том, что повторение уже ожидает.
- Пустое состояние явно сообщает, что отсутствие повторений не ограничивает доступ к колодам и карточкам.


## Этап 7 — резервное копирование и восстановление

- Экспорт резервной копии переведён на согласованный снимок базы данных в одной транзакции.
- Исправлена потеря поля `fsrsData` при экспорте/импорте состояний FSRS.
- Усилена проверка JSON: версия и параметры планировщика, уникальные ID, ссылки между сущностями, допустимые состояния, счётчики и конечность/диапазоны числовых значений.
- Восстановление выполняет замену данных только после полного разбора и проверки; сама замена остаётся одной транзакцией Room.
- После успешного восстановления очередь повторений обновляется сразу.
- Версия приложения: 0.5.0 (versionCode 5).


## 0.6.0 — TXT import and theme integration

- Added UTF-8 TXT codec with semicolon delimiter and Russian / English / Usage field order.
- Added TXT export and import into an existing deck.
- Added main-screen TXT import that creates a new deck and imports all cards in one Room transaction.
- Added automated TXT codec tests for Cyrillic, quoted delimiters, escaped quotes, multiline examples, headerless input and validation errors.
- Added persisted Light / Dark / System appearance selection and matching Material 3 color schemes.
- Learning mode now reveals the example together with the English answer.

## 0.6.1 — import validation and interaction polish

- Reject empty TXT files instead of reporting a successful zero-card import.
- Batch insertion for TXT imports into an existing deck.
- Added swipe navigation to practice and interval cards; removed previous/next controls from learning and practice.
- Practice and interval results display the submitted answer alongside the correct answer and example.
- Deck sorting preference is persisted; backup/restore controls moved to Settings.
- Dark mode uses the brighter green accent and theme-aware divider/surface colors.

## 0.6.2 — deck navigation and home screen
- Added deck search to the main screen; sorting is applied before filtering.
- Added card counts and next-review/new-card status to each deck row.
- Replaced immediate full-screen navigation on deck tap with an anchored floating menu that offers Learning, Practice, interval status, and deck-card management.
- Learning and Practice menu actions now open the corresponding mode directly; mode actions are disabled for empty decks.
- Preserved the deck details screen for adding, editing, deleting, and importing/exporting cards.


## 0.6.3 — import safety and project handoff
- TXT parser now rejects malformed quoting instead of silently accepting broken rows.
- TXT import accepts spaces before quoted fields and keeps semicolons, escaped quotes, CRLF and multiline examples.
- Importing TXT or CSV into an existing deck now inserts all cards in one Room transaction; a failed import cannot leave a partial batch.
- Main screen order now follows the approved hierarchy: description, search, create/import actions, then deck list and sorting.
- Added focused TXT codec regression tests and a core verification script.
- Added a Windows/Android Studio build guide and clarified the missing Gradle Wrapper launcher/JAR.


## 0.6.4 — Windows build preparation

- Added `prepare-windows.bat` and PowerShell bootstrap to obtain Gradle 8.9, verify its SHA-256 checksum, and generate the standard Gradle Wrapper files.
- Rewrote Windows build instructions with explicit prerequisites and APK output path.
- Ran the portable core smoke test successfully in the preparation environment.
- Android APK build remains unverified because Android SDK/Gradle are unavailable in the preparation environment.


## 0.6.5 — interval entry and example reveal flow

- Enabled the interval-review action in the deck popup; it now opens a deck-specific queue of new and currently due cards.
- Added a deck-level “Начать интервальные повторения” action so interval review can be started without going through the global dashboard.
- The deck-specific review queue is captured at session start, so cards remain visible after submitting an answer until the user advances.
- Added a clear empty state and return action when a deck has no new or due cards; other deck modes remain available.
- Learning now reveals the English answer first and makes the example available through a separate button.
- Practice and interval modes now offer the example through a separate button after the user enters an answer.
- Correct answers highlight the card with the green accent; incorrect answers use a restrained red tint.
- Ran the portable TXT/CSV/FSRS core smoke test successfully. Android/Compose compilation and device appearance remain unverified.
