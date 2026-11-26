package com.example.flashcards.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.example.flashcards.data.BackupManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flashcards.data.DeckEntity
import com.example.flashcards.data.FlashCardEntity
import com.example.flashcards.data.DueCardRow


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashCardsApp(viewModel: FlashCardsViewModel, themeMode: String = "light", onThemeModeChange: (String) -> Unit = {}) {
    val decks by viewModel.decks.collectAsState()
    val dueRows by viewModel.dueCards().collectAsState(initial = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { runCatching { BackupManager.export(context, uri, viewModel.daoForBackup()) }.onSuccess { Toast.makeText(context, "Резервная копия сохранена", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Ошибка: ${it.message}", Toast.LENGTH_LONG).show() } }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingRestoreUri = uri }
    var selectedTab by remember { mutableStateOf(0) }
    var reviewSessionActive by remember { mutableStateOf(false) }
    var reviewSessionRows by remember { mutableStateOf(emptyList<DueCardRow>()) }
    var selectedDeck by remember { mutableStateOf<DeckEntity?>(null) }
    var deckStartMode by remember { mutableStateOf<String?>(null) }
    var autoStartLearningAfterFirstCard by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDeckDialog by remember { mutableStateOf(false) }
    var deckName by remember { mutableStateOf("") }
    var mainDeckSearch by remember { mutableStateOf("") }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(context.getSharedPreferences("flashcards_settings", android.content.Context.MODE_PRIVATE).getString("deck_sort", "newest") ?: "newest") }
    val sortedDecks = remember(decks, sortMode, mainDeckSearch) { (if (sortMode == "name") decks.sortedBy { it.name.lowercase(Locale.ROOT) } else decks.sortedByDescending { it.createdAt }).filter { it.name.contains(mainDeckSearch.trim(), ignoreCase = true) } }
    var showImportNameDialog by remember { mutableStateOf(false) }
    var importDeckName by remember { mutableStateOf("") }
    var requestedImportDeckName by remember { mutableStateOf("") }
    val importDeckTxt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { runCatching {
            val content = withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("Не удалось прочитать файл") }
            val parsed = com.example.flashcards.data.CardTxtCodec.decode(content)
            if (parsed.errors.isNotEmpty()) error(parsed.errors.take(8).joinToString("\n"))
            val deckId = viewModel.importTxtDeck(requestedImportDeckName, parsed.cards.map { com.example.flashcards.data.ImportedCardRecord(it.englishWord, it.russianTranslation, it.example) })
            selectedDeck = viewModel.getDeck(deckId) ?: error("Созданная колода не найдена")
            deckStartMode = "learning"
            autoStartLearningAfterFirstCard = false
            parsed.cards.size
        }.onSuccess { Toast.makeText(context, "Создана колода «$requestedImportDeckName»: $it карточек", Toast.LENGTH_LONG).show() }.onFailure { Toast.makeText(context, "Импорт не выполнен: ${it.message}", Toast.LENGTH_LONG).show() } }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(selectedDeck?.name ?: if (selectedTab == 0) "FlashCards" else "Повторение", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { if (selectedDeck != null) IconButton(onClick = { selectedDeck = null; deckStartMode = null; autoStartLearningAfterFirstCard = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") } },
                actions = {
                    if (selectedDeck != null) {
                        IconButton(onClick = { deckName = selectedDeck!!.name; showRenameDialog = true }) { Icon(Icons.Default.Edit, "Переименовать колоду") }
                        IconButton(onClick = { showDeleteDeckDialog = true }) { Icon(Icons.Default.DeleteOutline, "Удалить колоду") }
                    } else {
                        IconButton(onClick = { showSettingsDialog = true }) { Icon(Icons.Default.Settings, "Настройки") }
                    }
                }
            )
        },
        bottomBar = {
            if (selectedDeck == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0; reviewSessionActive = false; reviewSessionRows = emptyList() }, icon = { Text("▤") }, label = { Text("Колоды") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1; reviewSessionActive = false; reviewSessionRows = emptyList() }, icon = { Text("◷") }, label = { Text("Повторение") })
            }
        }
    ) { padding ->
        when {
            selectedDeck != null -> DeckDetailScreen(
                selectedDeck!!, viewModel, Modifier.padding(padding), deckStartMode,
                autoStartLearningAfterFirstCard,
                onAutoStartConsumed = { autoStartLearningAfterFirstCard = false }
            )
            selectedTab == 0 -> Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Слова и выражения для изучения", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
                OutlinedTextField(value = mainDeckSearch, onValueChange = { mainDeckSearch = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Поиск колоды") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { deckName = ""; showCreateDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Text("  Создать колоду")
                    }
                    androidx.compose.material3.OutlinedButton(onClick = { importDeckName = ""; showImportNameDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Импортировать")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) {
                    Text("Мои колоды", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { sortExpanded = true }) { Text(if (sortMode == "name") "По названию" else "Сначала новые") }
                        DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                            DropdownMenuItem(text = { Text("Сначала новые") }, onClick = { sortMode = "newest"; context.getSharedPreferences("flashcards_settings", android.content.Context.MODE_PRIVATE).edit().putString("deck_sort", sortMode).apply(); sortExpanded = false })
                            DropdownMenuItem(text = { Text("По названию") }, onClick = { sortMode = "name"; context.getSharedPreferences("flashcards_settings", android.content.Context.MODE_PRIVATE).edit().putString("deck_sort", sortMode).apply(); sortExpanded = false })
                        }
                    }
                }
                if (decks.isEmpty()) EmptyState("Пока нет колод", "Создайте первую колоду, чтобы начать")
                else if (sortedDecks.isEmpty()) EmptyState("Ничего не найдено", "Измените поисковый запрос")
                else LazyColumn(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(sortedDecks, key = { it.id }) { deck ->
                        var menuExpanded by remember(deck.id) { mutableStateOf(false) }
                        val nextDue by viewModel.nextDueAt(deck.id).collectAsState(initial = null)
                        val newCards by viewModel.newCardCount(deck.id).collectAsState(initial = 0)
                        val cardCount by viewModel.observeCardCount(deck.id).collectAsState(initial = 0)
                        Box {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { menuExpanded = true }) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("▤", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
                                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                        Text(deck.name, fontWeight = FontWeight.Medium)
                                        Text("$cardCount карточек", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                        Text(if (newCards > 0) "$newCards новых карточек · доступны в любое время" else nextDue?.let { if (it <= System.currentTimeMillis()) "Есть карточки к повторению" else "Следующее повторение: ${Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM, HH:mm", Locale.getDefault()))}" } ?: "Нет запланированных повторений", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Text("⋮", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
                                }
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(text = { Text("Изучение") }, enabled = cardCount > 0, onClick = { menuExpanded = false; autoStartLearningAfterFirstCard = false; deckStartMode = "learning"; selectedDeck = deck })
                                DropdownMenuItem(text = { Text("Тренировка") }, enabled = cardCount > 0, onClick = { menuExpanded = false; autoStartLearningAfterFirstCard = false; deckStartMode = "training"; selectedDeck = deck })
                                HorizontalDivider()
                                DropdownMenuItem(
                                    enabled = cardCount > 0,
                                    text = { Column {
                                        Text("Интервальные повторения", fontWeight = FontWeight.Medium)
                                        Text(if (newCards > 0) "$newCards новых карточек" else nextDue?.let { if (it <= System.currentTimeMillis()) "Есть карточки к повторению" else "Следующее: ${Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale.getDefault()))}" } ?: "Пока не запланированы", fontSize = 12.sp)
                                    } },
                                    onClick = { menuExpanded = false; autoStartLearningAfterFirstCard = false; deckStartMode = "interval"; selectedDeck = deck }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Карточки колоды") }, onClick = { menuExpanded = false; autoStartLearningAfterFirstCard = false; deckStartMode = null; selectedDeck = deck })
                            }
                        }
                    }
                }
            }
            else -> if (reviewSessionActive && reviewSessionRows.isNotEmpty()) {
                IntervalReviewScreen(reviewSessionRows, viewModel, Modifier.padding(padding), onFinish = { reviewSessionActive = false; reviewSessionRows = emptyList() })
            } else {
                ReviewDashboardScreen(dueRows, Modifier.padding(padding), onStart = { reviewSessionRows = dueRows; reviewSessionActive = true })
            }
        }
    }

    if (showCreateDialog) NameDialog("Новая колода", deckName, { deckName = it }, "Создать", {
        val requestedName = deckName
        showCreateDialog = false
        scope.launch {
            runCatching { viewModel.createDeck(requestedName) }
                .onSuccess { deck ->
                    selectedDeck = deck
                    deckStartMode = null
                    autoStartLearningAfterFirstCard = true
                }
                .onFailure { Toast.makeText(context, "Не удалось создать колоду: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }) { showCreateDialog = false }
    if (showImportNameDialog) NameDialog("Импорт TXT в новую колоду", importDeckName, { importDeckName = it }, "Выбрать файл", {
        requestedImportDeckName = importDeckName.trim()
        showImportNameDialog = false
        importDeckTxt.launch(arrayOf("text/plain", "text/*"))
    }) { showImportNameDialog = false }
    if (showRenameDialog && selectedDeck != null) NameDialog("Переименовать колоду", deckName, { deckName = it }, "Сохранить", {
        val current = selectedDeck!!
        viewModel.renameDeck(current.id, deckName)
        selectedDeck = current.copy(name = deckName.trim())
        showRenameDialog = false
    }) { showRenameDialog = false }
    if (showDeleteDeckDialog && selectedDeck != null) AlertDialog(
        onDismissRequest = { showDeleteDeckDialog = false },
        title = { Text("Удалить колоду?") },
        text = { Text("Колода «${selectedDeck!!.name}» и все её карточки будут удалены.") },
        confirmButton = { TextButton(onClick = { viewModel.deleteDeck(selectedDeck!!.id); selectedDeck = null; deckStartMode = null; autoStartLearningAfterFirstCard = false; showDeleteDeckDialog = false }) { Text("Удалить", color = Color(0xFFB3261E)) } },
        dismissButton = { TextButton(onClick = { showDeleteDeckDialog = false }) { Text("Отмена") } }
    )
    if (showSettingsDialog) AlertDialog(
        onDismissRequest = { showSettingsDialog = false },
        title = { Text("Оформление") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("light" to "Светлая", "dark" to "Тёмная", "system" to "Как в системе").forEach { (value, label) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onThemeModeChange(value) }) {
                    RadioButton(selected = themeMode == value, onClick = { onThemeModeChange(value) })
                    Text(label)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showSettingsDialog = false; backupExport.launch("flashcards-backup.json") }, modifier = Modifier.weight(1f)) { Text("Сохранить копию") }
                TextButton(onClick = { showSettingsDialog = false; backupImport.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.weight(1f)) { Text("Восстановить") }
            }
        } },
        confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Готово") } }
    )
    pendingRestoreUri?.let { uri -> AlertDialog(
        onDismissRequest = { pendingRestoreUri = null },
        title = { Text("Восстановить резервную копию?") },
        text = { Text("Текущие колоды, карточки и история повторений будут заменены данными из файла. Продолжить?") },
        confirmButton = { TextButton(onClick = { pendingRestoreUri = null; scope.launch { runCatching { BackupManager.restore(context, uri, viewModel.daoForBackup()) }.onSuccess { viewModel.refreshAfterRestore(); Toast.makeText(context, "Резервная копия восстановлена", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Файл не восстановлен: ${it.message}", Toast.LENGTH_LONG).show() } } }) { Text("Восстановить") } },
        dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text("Отмена") } }
    ) }
}

@Composable
private fun ReviewDashboardScreen(rows: List<DueCardRow>, modifier: Modifier = Modifier, onStart: () -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val startOfToday = remember { java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli() }
    val newCount = rows.count { it.dueAt == null }
    val overdueCount = rows.count { it.dueAt != null && it.dueAt < startOfToday }
    val todayCount = rows.size - newCount - overdueCount
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text("Повторение", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Text("Карточки, которым уже подошло время повторения", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReviewCountCard("Всего", rows.size, Modifier.weight(1f))
            ReviewCountCard("Новые", newCount, Modifier.weight(1f))
            ReviewCountCard("Просрочено", overdueCount, Modifier.weight(1f))
        }
        if (rows.isNotEmpty()) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Начать повторение · ${rows.size}")
            }
            Text("Сегодня: $todayCount", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.id }) { card ->
                    val status = when {
                        card.dueAt == null -> "Новая карточка"
                        card.dueAt < startOfToday -> "Просрочено"
                        else -> "Сегодня"
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(13.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(card.russianTranslation, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(status, color = if (status == "Просрочено") Color(0xFFB3261E) else MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                            Text("${card.deckName} · ${card.englishWord}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        } else {
            EmptyState("На сегодня повторений нет", "Новых и просроченных карточек сейчас нет. Все колоды доступны в разделе «Колоды».", Modifier.weight(1f))
        }
    }
}

@Composable
private fun ReviewCountCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IntervalReviewScreen(rows: List<DueCardRow>, vm: FlashCardsViewModel, modifier: Modifier = Modifier, onFinish: () -> Unit) {
    var index by remember(rows.map { it.id }) { mutableStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var correct by remember { mutableStateOf(false) }
    var showExample by remember { mutableStateOf(false) }
    LaunchedEffect(rows.map { it.id }) { index = 0; answer = ""; checked = false; correct = false; showExample = false }
    if (rows.isEmpty()) {
        Column(modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState("На сегодня повторений нет", "В этой колоде сейчас нет новых или ожидающих карточек. Колода остаётся доступной для изучения и тренировки.", Modifier.weight(1f))
            TextButton(onClick = onFinish, modifier = Modifier.padding(top = 12.dp)) { Text("Вернуться к колоде") }
        }
        return
    }
    val safeIndex = index.coerceIn(0, rows.lastIndex)
    val card = rows[safeIndex]
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Интервальное повторение", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text("${rows.size} карточек ожидают повторения · ${card.deckName}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Text("${safeIndex + 1} / ${rows.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(Modifier.weight(1f).fillMaxWidth().pointerInput(index, rows.size) {
            var dragDistance = 0f
            detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> dragDistance += amount }, onDragEnd = {
                val next = when { dragDistance > 70f -> safeIndex - 1; dragDistance < -70f -> safeIndex + 1; else -> safeIndex }
                if (next != safeIndex && next in rows.indices) { index = next; answer = ""; checked = false; correct = false; showExample = false }
            })
        }, colors = CardDefaults.cardColors(containerColor = when {
            checked && correct -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            checked && !correct -> Color(0xFFB3261E).copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.surface
        }), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ПЕРЕВОД", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, letterSpacing = 1.sp)
                Text(card.russianTranslation, fontSize = 27.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 24.dp))
                OutlinedTextField(answer, { if (!checked) answer = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !checked, label = { Text("Введите английское слово") })
                if (!checked) Button(onClick = {
                    correct = answer.trim().equals(card.englishWord.trim(), ignoreCase = true)
                    checked = true
                    vm.submitIntervalAnswer(card.id, correct)
                }, enabled = answer.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Проверить") }
                else {
                    Text(if (correct) "Верно · следующее повторение запланировано" else "Неверно · карточка вернётся через 10 минут", color = if (correct) MaterialTheme.colorScheme.primary else Color(0xFFB3261E), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                    Text("Ваш ответ: ${answer.trim()}", color = if (correct) MaterialTheme.colorScheme.primary else Color(0xFFB3261E), modifier = Modifier.padding(top = 8.dp))
                    Text("Правильный ответ: ${card.englishWord}", fontSize = 20.sp, color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 4.dp))
                }
                if (answer.isNotBlank()) {
                    if (!showExample) TextButton(onClick = { showExample = true }, modifier = Modifier.padding(top = 12.dp)) { Text("Показать пример") }
                    else Text(card.example.ifBlank { "Пример не добавлен" }, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onFinish) { Text("Завершить") }
            TextButton(onClick = { index = (safeIndex + 1).coerceAtMost(rows.lastIndex); answer = ""; checked = false; correct = false; showExample = false }, enabled = safeIndex < rows.lastIndex) { Text("Следующая карточка →") }
        }
    }
}

@Composable
private fun DeckDetailScreen(
    deck: DeckEntity,
    vm: FlashCardsViewModel,
    modifier: Modifier = Modifier,
    startMode: String? = null,
    autoStartLearningWhenCardsAdded: Boolean = false,
    onAutoStartConsumed: () -> Unit = {}
) {
    val cards by vm.observeCards(deck.id).collectAsState(initial = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val csvExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(com.example.flashcards.data.CardCsvCodec.encode(cards.map { c -> com.example.flashcards.data.CardCsvCodec.CsvCard(c.englishWord, c.russianTranslation, c.example) })) } ?: error("Не удалось сохранить CSV") } }.onSuccess { Toast.makeText(context, "CSV экспортирован", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Ошибка экспорта: ${it.message}", Toast.LENGTH_LONG).show() } }
    }
    val csvImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { runCatching {
            val csv = withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("Не удалось прочитать файл") }
            val parsed = com.example.flashcards.data.CardCsvCodec.decode(csv)
            if (parsed.errors.isNotEmpty()) error(parsed.errors.take(5).joinToString("\n"))
            vm.addImportedCards(deck.id, parsed.cards.map { com.example.flashcards.data.ImportedCardRecord(it.englishWord, it.russianTranslation, it.example) })
        }.onSuccess { Toast.makeText(context, "Импортировано карточек: $it", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Импорт отменён: ${it.message}", Toast.LENGTH_LONG).show() } }
    }
    val txtExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch { runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) {
            val content = com.example.flashcards.data.CardTxtCodec.encode(cards.map { c -> com.example.flashcards.data.CardTxtCodec.TxtCard(c.russianTranslation, c.englishWord, c.example) })
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) } ?: error("Не удалось сохранить TXT")
        } }.onSuccess { Toast.makeText(context, "TXT экспортирован", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Ошибка экспорта: ${it.message}", Toast.LENGTH_LONG).show() } }
    }
    val txtImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { runCatching {
            val content = withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("Не удалось прочитать файл") }
            val parsed = com.example.flashcards.data.CardTxtCodec.decode(content)
            if (parsed.errors.isNotEmpty()) error(parsed.errors.take(8).joinToString("\n"))
            vm.addImportedCards(deck.id, parsed.cards.map { com.example.flashcards.data.ImportedCardRecord(it.englishWord, it.russianTranslation, it.example) })
        }.onSuccess { Toast.makeText(context, "Импортировано карточек: $it", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, "Импорт отменён: ${it.message}", Toast.LENGTH_LONG).show() } }
    }
    var search by remember(deck.id) { mutableStateOf("") }
    var learningMode by remember(deck.id, startMode) { mutableStateOf(startMode == "learning") }
    var trainingMode by remember(deck.id, startMode) { mutableStateOf(startMode == "training") }
    var intervalMode by remember(deck.id, startMode) { mutableStateOf(startMode == "interval") }
    var intervalSessionRows by remember(deck.id, startMode) { mutableStateOf(emptyList<DueCardRow>()) }
    var learningIndex by remember(deck.id) { mutableStateOf(0) }
    var answer by remember(deck.id) { mutableStateOf("") }
    var answerChecked by remember(deck.id) { mutableStateOf(false) }
    var answerCorrect by remember(deck.id) { mutableStateOf(false) }
    var trainingShowExample by remember(deck.id) { mutableStateOf(false) }
    var showWord by remember(deck.id) { mutableStateOf(false) }
    var showExample by remember(deck.id) { mutableStateOf(false) }
    var autoStartPending by remember(deck.id) { mutableStateOf(autoStartLearningWhenCardsAdded) }
    LaunchedEffect(deck.id, cards.size, autoStartPending) {
        if (autoStartPending && cards.isNotEmpty()) {
            learningMode = true
            trainingMode = false
            intervalMode = false
            learningIndex = 0
            showWord = false
            showExample = false
            answer = ""
            answerChecked = false
            autoStartPending = false
            onAutoStartConsumed()
        }
    }
    LaunchedEffect(deck.id, intervalMode) {
        if (intervalMode) intervalSessionRows = vm.dueCardsForDeckSnapshot(deck.id)
    }
    LaunchedEffect(deck.id, startMode) {
        learningIndex = 0
        answer = ""
        answerChecked = false
        answerCorrect = false
        showWord = false
        showExample = false
    }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FlashCardEntity?>(null) }
    var deleting by remember { mutableStateOf<FlashCardEntity?>(null) }
    val visibleCards = if (search.isBlank()) cards else cards.filter {
        it.englishWord.contains(search, ignoreCase = true) || it.russianTranslation.contains(search, ignoreCase = true)
    }
    if (intervalMode) {
        IntervalReviewScreen(
            rows = intervalSessionRows,
            vm = vm,
            modifier = modifier,
            onFinish = { intervalMode = false; intervalSessionRows = emptyList() }
        )
        return
    }
    if (trainingMode) {
        TrainingSession(
            cards = cards,
            index = learningIndex.coerceIn(0, (cards.size - 1).coerceAtLeast(0)),
            answer = answer,
            checked = answerChecked,
            correct = answerCorrect,
            showExample = trainingShowExample,
            onAnswerChange = { answer = it; answerChecked = false; trainingShowExample = false },
            onCheck = { answerCorrect = answer.trim().equals(cards[learningIndex].englishWord.trim(), ignoreCase = true); answerChecked = true },
            onRevealExample = { trainingShowExample = true },
            onBack = { trainingMode = false; answer = ""; answerChecked = false; trainingShowExample = false },
            onMove = { next -> learningIndex = next.coerceIn(0, cards.lastIndex); answer = ""; answerChecked = false; trainingShowExample = false }
        )
        return
    }
    if (learningMode) {
        LearningSession(
            cards = cards,
            index = learningIndex.coerceIn(0, (cards.size - 1).coerceAtLeast(0)),
            showWord = showWord,
            showExample = showExample,
            onRevealWord = { showWord = true; showExample = false },
            onRevealExample = { showExample = true },
            onBack = { learningMode = false; showWord = false; showExample = false },
            onMove = { next -> learningIndex = next.coerceIn(0, cards.lastIndex); showWord = false; showExample = false }
        )
        return
    }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text("${cards.size} карточек", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        val newCardsInDeck by vm.newCardCount(deck.id).collectAsState(initial = 0)
        val nextDueAt by vm.nextDueAt(deck.id).collectAsState(initial = null)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(Modifier.padding(13.dp)) {
                Text("Интервальные повторения", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                if (newCardsInDeck > 0) Text("Новых карточек: $newCardsInDeck — доступны для первого повторения", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Text(nextDueAt?.let { due ->
                    if (due <= System.currentTimeMillis()) "Есть карточки, ожидающие повторения"
                    else "Ближайшее повторение: " + Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale.getDefault()))
                } ?: if (newCardsInDeck > 0) "Сначала будут предложены новые карточки" else "Пока нет запланированных повторений", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Button(onClick = { intervalSessionRows = emptyList(); intervalMode = true }, enabled = cards.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(14.dp)) { Text("Начать интервальные повторения") }
        Button(onClick = { if (cards.isNotEmpty()) { learningMode = true; learningIndex = 0; showWord = false; showExample = false } }, enabled = cards.isNotEmpty(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Начать изучение") }
        Button(onClick = { if (cards.isNotEmpty()) { trainingMode = true; learningIndex = 0; answer = ""; answerChecked = false } }, enabled = cards.isNotEmpty(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Начать тренировку") }
        OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true, placeholder = { Text("Поиск по словам и переводу") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        Button(onClick = { editing = null; showEditor = true }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Text("  Добавить карточку")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { txtImport.launch(arrayOf("text/plain", "text/*")) }, modifier = Modifier.weight(1f)) { Text("Импорт TXT") }
            TextButton(onClick = { txtExport.launch("${deck.name}.txt") }, modifier = Modifier.weight(1f), enabled = cards.isNotEmpty()) { Text("Экспорт TXT") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { csvImport.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel")) }, modifier = Modifier.weight(1f)) { Text("Импорт CSV") }
            TextButton(onClick = { csvExport.launch("${deck.name}.csv") }, modifier = Modifier.weight(1f), enabled = cards.isNotEmpty()) { Text("Экспорт CSV") }
        }
        if (visibleCards.isEmpty()) EmptyState(if (cards.isEmpty()) "В колоде пока нет карточек" else "Ничего не найдено", if (cards.isEmpty()) "Добавьте первое английское слово и его перевод." else "Попробуйте изменить запрос.")
        else LazyColumn(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleCards, key = { it.id }) { card ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(card.englishWord, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            IconButton(onClick = { editing = card; showEditor = true }) { Icon(Icons.Default.Edit, "Изменить") }
                            IconButton(onClick = { deleting = card }) { Icon(Icons.Default.DeleteOutline, "Удалить") }
                        }
                        Text(card.russianTranslation, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                        if (card.example.isNotBlank()) Text(card.example, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
    if (showEditor) CardEditorDialog(editing, onDismiss = { showEditor = false }, onSave = { english, russian, example ->
        if (editing == null) vm.addCard(deck.id, english, russian, example) else vm.updateCard(editing!!.id, english, russian, example)
        showEditor = false
    })
    deleting?.let { card -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Удалить карточку?") }, text = { Text(card.englishWord) }, confirmButton = { TextButton(onClick = { vm.deleteCard(card.id); deleting = null }) { Text("Удалить", color = Color(0xFFB3261E)) } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } }) }
}

@Composable
private fun TrainingSession(
    cards: List<FlashCardEntity>,
    index: Int,
    answer: String,
    checked: Boolean,
    correct: Boolean,
    showExample: Boolean,
    onAnswerChange: (String) -> Unit,
    onCheck: () -> Unit,
    onRevealExample: () -> Unit,
    onBack: () -> Unit,
    onMove: (Int) -> Unit
) {
    if (cards.isEmpty()) return
    val card = cards[index]
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Тренировка", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("${index + 1} / ${cards.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(Modifier.weight(1f).fillMaxWidth().pointerInput(index, cards.size) {
            var dragDistance = 0f
            detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> dragDistance += amount }, onDragEnd = {
                if (dragDistance > 70f) onMove(index - 1) else if (dragDistance < -70f) onMove(index + 1)
            })
        }, colors = CardDefaults.cardColors(containerColor = when {
            checked && correct -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            checked && !correct -> Color(0xFFB3261E).copy(alpha = 0.08f)
            else -> MaterialTheme.colorScheme.surface
        }), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ПЕРЕВОД", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, letterSpacing = 1.sp)
                Text(card.russianTranslation, fontSize = 27.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 24.dp))
                OutlinedTextField(value = answer, onValueChange = onAnswerChange, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Введите английское слово") }, enabled = !checked)
                if (!checked) Button(onClick = onCheck, enabled = answer.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Проверить") }
                else {
                    Text(if (correct) "Верно" else "Неверно", color = if (correct) MaterialTheme.colorScheme.primary else Color(0xFFB3261E), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                    Text("Ваш ответ: ${answer.trim()}", color = if (correct) MaterialTheme.colorScheme.primary else Color(0xFFB3261E), fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                    Text("Правильный ответ: ${card.englishWord}", color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                }
                if (answer.isNotBlank()) {
                    if (!showExample) TextButton(onClick = onRevealExample, modifier = Modifier.padding(top = 12.dp)) { Text("Показать пример") }
                    else Text(card.example.ifBlank { "Пример не добавлен" }, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Завершить тренировку") }
    }
}

@Composable
private fun LearningSession(
    cards: List<FlashCardEntity>,
    index: Int,
    showWord: Boolean,
    showExample: Boolean,
    onRevealWord: () -> Unit,
    onRevealExample: () -> Unit,
    onBack: () -> Unit,
    onMove: (Int) -> Unit
) {
    if (cards.isEmpty()) return
    val card = cards[index]
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Изучение", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("${index + 1} / ${cards.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(
            Modifier.weight(1f).fillMaxWidth().pointerInput(index, cards.size) {
                var dragDistance = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> dragDistance += amount },
                    onDragEnd = { if (dragDistance > 70f) onMove(index - 1) else if (dragDistance < -70f) onMove(index + 1) }
                )
            },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ПЕРЕВОД", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, letterSpacing = 1.sp)
                Text(card.russianTranslation, fontSize = 27.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                HorizontalDivider(Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.outline)
                if (showWord) {
                    Text(card.englishWord, fontSize = 24.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                    if (!showExample) Button(onClick = onRevealExample, shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(top = 18.dp)) { Text("Показать пример") }
                    else Text(card.example.ifBlank { "Пример не добавлен" }, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 22.dp))
                } else Button(onClick = onRevealWord, shape = RoundedCornerShape(12.dp)) { Text("Показать ответ") }
            }
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Завершить изучение") }
    }
}

@Composable
private fun CardEditorDialog(card: FlashCardEntity?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var english by remember(card?.id) { mutableStateOf(card?.englishWord.orEmpty()) }
    var russian by remember(card?.id) { mutableStateOf(card?.russianTranslation.orEmpty()) }
    var example by remember(card?.id) { mutableStateOf(card?.example.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (card == null) "Новая карточка" else "Изменить карточку") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(english, { english = it }, label = { Text("English word") }, singleLine = true)
            OutlinedTextField(russian, { russian = it }, label = { Text("Русский перевод") }, singleLine = true)
            OutlinedTextField(example, { example = it }, label = { Text("Пример употребления") }, minLines = 2)
        } },
        confirmButton = { TextButton(onClick = { onSave(english, russian, example) }, enabled = english.isNotBlank() && russian.isNotBlank()) { Text("Сохранить", color = MaterialTheme.colorScheme.primary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun NameDialog(title: String, value: String, onValue: (String) -> Unit, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { OutlinedTextField(value, onValue, singleLine = true, label = { Text("Название") }) }, confirmButton = { TextButton(onClick = onConfirm, enabled = value.isNotBlank()) { Text(action, color = MaterialTheme.colorScheme.primary) } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun EmptyState(title: String, description: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}
