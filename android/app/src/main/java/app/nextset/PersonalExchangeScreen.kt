package app.nextset

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val telegramUsernamePattern = Regex("[A-Za-z0-9_]{5,32}")
private const val telegramStartPrompt = "Открой бота и нажми Start."

internal fun createReportShareIntent(
    context: Context,
    session: TrainingSession,
    profileName: String,
    unit: WeightUnit,
    history: List<TrainingSession>,
): Intent {
    val directory = File(context.cacheDir, "exchange")
    check(directory.isDirectory || directory.mkdirs()) { "Не удалось подготовить файлы отчёта." }
    val expiredBefore = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    directory.listFiles()?.filter { it.name.startsWith("share-") && it.lastModified() < expiredBefore }?.forEach { it.delete() }

    val files = mutableListOf<File>()
    fun save(extension: String, create: () -> ByteArray): Uri {
        val file = File.createTempFile("share-", extension, directory)
        files.add(file)
        val bytes = create()
        try {
            file.writeBytes(bytes)
        } finally {
            bytes.fill(0)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    try {
        val cardUri = save(".jpg") { WorkoutReportCard.create(session, profileName, unit, history) }
        val pdfUri = save(".pdf") { WorkoutReportPdf.create(session, profileName, unit) }
        val archiveUri = save(".rptworkouts") { encodeResultExport(listOf(session)) }
        return Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(cardUri, pdfUri, archiveUri))
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/jpeg", "application/pdf", "application/octet-stream"))
            putExtra(Intent.EXTRA_SUBJECT, "Отчёт тренировки · ${session.planName}")
            clipData = ClipData.newUri(context.contentResolver, session.planName, cardUri).apply {
                addItem(ClipData.Item(pdfUri))
                addItem(ClipData.Item(archiveUri))
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } catch (error: Exception) {
        files.forEach { it.delete() }
        throw error
    }
}

@Composable
internal fun PersonalExchangeScreen(
    state: DiarySnapshot,
    vm: DiaryViewModel,
    modifier: Modifier,
    reportSessionId: String?,
    onReportOpened: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val preferences = remember(context) { context.getSharedPreferences("telegram_profile", android.content.Context.MODE_PRIVATE) }
    val profile = state.profiles.firstOrNull { it.kind == ProfileKind.PERSONAL }
    val history = state.history.filter { it.ownerId == personalProfileId && it.status == SessionStatus.COMPLETED && it.endedAt != null }
    val historyUnavailableMessage = when {
        state.loading -> "Загружаем завершённые тренировки…"
        state.activeProfileId != personalProfileId -> "Открой личный дневник, чтобы выбрать тренировку."
        else -> "Завершённых тренировок пока нет."
    }
    var username by rememberSaveable { mutableStateOf(preferences.getString("username", "").orEmpty()) }
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var choosingReport by rememberSaveable { mutableStateOf(false) }
    var selectedSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var status by rememberSaveable { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var statusRequest by remember { mutableStateOf(0) }
    var inviteRequest by remember { mutableStateOf(0) }
    var routeBeforeInvite by remember { mutableStateOf<String?>(null) }
    var telegramProfile by remember { mutableStateOf<TelegramProfile?>(null) }
    var telegramKey by remember(preferences) { mutableStateOf("") }
    var telegramKeyUnavailable by remember(preferences) { mutableStateOf(false) }

    LaunchedEffect(preferences) {
        runCatching {
            withContext(Dispatchers.IO) { TelegramCredentialStore.load(preferences, telegramRelayBaseUrl) }
        }.onSuccess { telegramKey = it.orEmpty() }
            .onFailure { telegramKeyUnavailable = true }
    }

    LaunchedEffect(reportSessionId) {
        if (reportSessionId != null) {
            selectedSessionId = reportSessionId
            choosingReport = true
            onReportOpened()
        }
    }

    fun share(intent: Intent, title: String): Boolean = runCatching {
        context.startActivity(Intent.createChooser(intent, title))
        true
    }.getOrElse {
        status = "Не удалось открыть меню отправки."
        false
    }

    fun applyTelegramProfile(connected: TelegramProfile) {
        telegramProfile = connected
        if (connected.connected) {
            connected.name?.takeIf { it != profile?.name }?.let { vm.renameProfile(personalProfileId, it) }
            val handle = connected.username.orEmpty()
            if (username != handle) {
                preferences.edit().putString("username", handle).apply()
                username = handle
            }
        }
    }

    fun pairTelegram() {
        scope.launch {
            working = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val link = TelegramRelay.createLink()
                    TelegramCredentialStore.save(preferences, telegramRelayBaseUrl, link.second)
                    link
                }
            }.onSuccess { (code, key) ->
                telegramKeyUnavailable = false
                telegramProfile = null
                routeBeforeInvite = null
                telegramKey = key
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("$telegramBotUrl?start=bind_$code"))
                runCatching { context.startActivity(intent) }
                    .onSuccess { status = telegramStartPrompt }
                    .onFailure { status = "Не удалось открыть Telegram." }
            }.onFailure { status = "Не удалось создать или сохранить привязку Telegram." }
            working = false
        }
    }

    fun refreshTelegram() {
        if (telegramKey.isBlank()) {
            status = "Сначала привяжи Telegram-аккаунт."
            return
        }
        val request = ++statusRequest
        scope.launch {
            working = true
            status = "Обновляем статус Telegram…"
            try {
                val refreshed = withContext(Dispatchers.IO) { TelegramRelay.profile(telegramKey) }
                if (request == statusRequest) {
                    applyTelegramProfile(refreshed)
                    status = if (refreshed.connected) "Telegram подключён." else "Ожидает подтверждения в Telegram."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Не удалось проверить Telegram."
            } finally {
                working = false
            }
        }
    }

    fun createTelegramInvite() {
        if (telegramKey.isBlank()) {
            status = "Сначала привяжи Telegram-аккаунт."
            return
        }
        scope.launch {
            working = true
            runCatching { withContext(Dispatchers.IO) { TelegramRelay.invite(telegramKey) } }
                .onSuccess { code ->
                    val shared = share(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "ID Next Set: ${profile?.publicId.orEmpty()}\n$telegramBotUrl?start=coach_$code")
                        },
                        "Приглашение тренера",
                    )
                    if (shared) {
                        routeBeforeInvite = telegramProfile?.routeId
                        inviteRequest++
                        status = "Приглашение тренера подготовлено."
                    }
                }
                .onFailure { status = it.message ?: "Не удалось создать приглашение." }
            working = false
        }
    }

    val applyLatestTelegramProfile by rememberUpdatedState(::applyTelegramProfile)
    LaunchedEffect(lifecycle, telegramKey, inviteRequest) {
        val key = telegramKey
        if (key.isBlank()) return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            repeat(25) { attempt ->
                if (attempt > 0) delay(5_000)
                if (!working && key == telegramKey) {
                    val request = ++statusRequest
                    val refreshed = try {
                        withContext(Dispatchers.IO) { TelegramRelay.profile(key) }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    if (refreshed != null && request == statusRequest && key == telegramKey) {
                        applyLatestTelegramProfile(refreshed)
                        if (refreshed.connected && status == telegramStartPrompt) status = ""
                        if (refreshed.routeId != null && refreshed.routeId != routeBeforeInvite) {
                            routeBeforeInvite = null
                            return@repeatOnLifecycle
                        }
                    }
                }
            }
        }
    }

    val saveArchive = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.exportWorkoutArchive(null) { bytes ->
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                                ?: error("Не удалось открыть файл")
                        }
                    }
                    status = if (result.isSuccess) "Копия сохранена." else "Не удалось записать копию."
                }
            }
        }
    }
    val restoreArchive = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                working = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { it.readLimited(maxExchangePayloadBytes) }
                            ?: error("Не удалось открыть файл")
                    }
                }
                result.onSuccess { bytes ->
                    vm.restoreWorkoutArchive(bytes) { changed, error ->
                        working = false
                        status = error ?: "Добавлено или обновлено тренировок: $changed."
                    }
                }.onFailure {
                    working = false
                    status = it.message ?: "Не удалось прочитать архив."
                }
            }
        }
    }

    fun submitReport(session: TrainingSession) {
        if (working) return
        val route = telegramProfile?.routeId ?: return
        val key = telegramKey.takeIf(String::isNotBlank) ?: return
        scope.launch {
            working = true
            status = "Отправляем тренировку…"
            try {
                withContext(Dispatchers.IO) {
                    val athlete = telegramProfile?.name ?: profile?.name ?: "Next Set"
                    val pdf = WorkoutReportPdf.create(session, athlete, state.settings.weightUnit)
                    val archive = encodeResultExport(listOf(session))
                    val card = WorkoutReportCard.create(session, athlete, state.settings.weightUnit, state.history)
                    try {
                        val payload = encodeDirectTelegramDelivery(session, route, pdf, archive, card)
                        try {
                            TelegramRelay.submitReport(key, payload)
                        } finally {
                            payload.fill(0)
                        }
                    } finally {
                        pdf.fill(0)
                        archive.fill(0)
                        card.fill(0)
                    }
                }
                status = "Тренировка отправлена тренеру в Telegram."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Не удалось отправить тренировку."
            } finally {
                working = false
            }
        }
    }

    fun shareReport(session: TrainingSession) {
        if (working) return
        scope.launch {
            working = true
            status = "Готовим файлы отчёта…"
            try {
                val intent = withContext(Dispatchers.IO) {
                    createReportShareIntent(context, session, profile?.name ?: "Next Set", state.settings.weightUnit, state.history)
                }
                if (share(intent, "Отправить отчет")) {
                    status = "Выберите мессенджер для отправки карточки, PDF и файла тренировки."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                status = error.message ?: "Не удалось подготовить файлы отчёта."
            } finally {
                working = false
            }
        }
    }

    ScreenColumn(modifier) {
        Text("Обмен", style = MaterialTheme.typography.headlineMedium)
        Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Пользователь", style = MaterialTheme.typography.titleMedium)
                Text(
                    telegramProfile?.name?.takeIf(String::isNotBlank)
                        ?: profile?.name?.takeIf(String::isNotBlank)
                        ?: "Имя не задано",
                    color = LocalPalette.current.text,
                    style = MaterialTheme.typography.titleLarge,
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                ) {
                    Text(
                        username.takeIf(String::isNotBlank)?.let { "@$it" } ?: "Ник не указан",
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                profile?.publicId?.takeIf(String::isNotBlank)?.let { publicId ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ID Next Set", style = MaterialTheme.typography.labelMedium, color = LocalPalette.current.muted)
                        Text(publicId, Modifier.testTag("profile-public-id"), color = LocalPalette.current.text)
                    }
                }
                OutlinedButton(
                    onClick = { editingProfile = true },
                    enabled = profile != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Изменить имя и Telegram") }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Статус Telegram", style = MaterialTheme.typography.titleMedium)
                val connected = telegramProfile
                if (!telegramConfigured) {
                    Text("Telegram не настроен для этой сборки.", color = LocalPalette.current.muted)
                } else if (telegramKeyUnavailable) {
                    Text("Не удалось открыть сохранённую привязку. Подключи Telegram заново.", color = LocalPalette.current.muted)
                } else if (connected?.connected == true) {
                    Text("Telegram подключён", color = LocalPalette.current.muted)
                    Text(
                        connected.routeId?.let { "Тренер · ${connected.trainerName ?: "имя не получено"}" }
                            ?: "Тренер не выбран",
                        color = LocalPalette.current.muted,
                    )
                } else {
                    Text(
                        if (connected == null && telegramKey.isNotBlank()) {
                            "Статус не обновлён"
                        } else if (connected != null) {
                            "Ожидает подтверждения в Telegram"
                        } else {
                            "Telegram не подключён"
                        },
                        color = LocalPalette.current.muted,
                    )
                }
                OutlinedButton(onClick = ::pairTelegram, enabled = telegramConfigured && !working, modifier = Modifier.fillMaxWidth()) {
                    Text(if (telegramKey.isBlank()) "Подключить Telegram" else "Перепривязать Telegram")
                }
                if (telegramKey.isNotBlank()) {
                    Button(onClick = ::refreshTelegram, enabled = !working, modifier = Modifier.fillMaxWidth()) {
                        Text("Обновить статус")
                    }
                }
                OutlinedButton(onClick = {
                    if (telegramProfile?.connected == true) {
                        createTelegramInvite()
                        return@OutlinedButton
                    }
                    val identity = profile ?: return@OutlinedButton
                    val handle = if (username.isBlank()) "" else " · @$username"
                    share(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            val text = "${identity.name}$handle\nID Next Set: ${identity.publicId}"
                            putExtra(Intent.EXTRA_TEXT, listOf(text, telegramBotUrl).filter(String::isNotBlank).joinToString("\n"))
                        },
                        "Передать ID тренеру",
                    )
                }, enabled = profile != null && !working, modifier = Modifier.fillMaxWidth()) { Text("Передать ID тренеру") }
                if (state.activeProfileId != personalProfileId) {
                    TextButton(onClick = {
                        vm.setActiveProfile(personalProfileId) { status = it ?: "Открыт личный дневник." }
                    }) { Text("Открыть личный дневник") }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Архив тренировок", style = MaterialTheme.typography.titleMedium)
                if (history.isEmpty()) Text(historyUnavailableMessage, color = LocalPalette.current.muted)
                Button(
                    onClick = {
                        selectedSessionId = null
                        choosingReport = true
                    },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Отправить тренировку") }
                OutlinedButton(
                    onClick = { saveArchive.launch("Next Set-тренировки.rptworkouts") },
                    enabled = history.isNotEmpty() && !working,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Сохранить локальную копию") }
                OutlinedButton(
                    onClick = { restoreArchive.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Загрузить тренировки из копии") }
            }
        }
        if (status.isNotBlank()) Text(status, color = LocalPalette.current.secondary)
    }

    if (editingProfile) {
        var nameDraft by rememberSaveable { mutableStateOf(profile?.name.orEmpty()) }
        var usernameDraft by rememberSaveable { mutableStateOf(username) }
        val handle = usernameDraft.trim().removePrefix("@")
        val validHandle = handle.isBlank() || telegramUsernamePattern.matches(handle)
        AlertDialog(
            onDismissRequest = { editingProfile = false },
            title = { Text("Имя и Telegram") },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        nameDraft,
                        { nameDraft = it.take(64) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Имя в Next Set") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        usernameDraft,
                        { usernameDraft = it.take(33) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Ник Telegram · @username") },
                        isError = !validHandle,
                        singleLine = true,
                    )
                    Text("При обновлении статуса имя и ник могут обновиться из Telegram.")
                }
            },
            confirmButton = {
                Button(enabled = nameDraft.isNotBlank() && validHandle, onClick = {
                    vm.renameProfile(personalProfileId, nameDraft.trim())
                    preferences.edit().putString("username", handle).apply()
                    username = handle
                    editingProfile = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingProfile = false }) { Text("Отмена") } },
        )
    }

    if (choosingReport) {
        val selected = history.firstOrNull { it.id == selectedSessionId }
        val route = telegramProfile?.takeIf { it.routeId != null }
        Dialog(onDismissRequest = { choosingReport = false }) {
            BoxWithConstraints {
                val dialogMaxHeight = maxHeight
                Surface(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(max = dialogMaxHeight * 0.9f)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Отправить тренировку", style = MaterialTheme.typography.headlineSmall)
                        Card(colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface)) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("Получатель", style = MaterialTheme.typography.labelMedium, color = LocalPalette.current.muted)
                                Text(
                                    route?.trainerName?.takeIf(String::isNotBlank)
                                        ?: if (route != null) {
                                            "Имя не получено из Telegram"
                                        } else {
                                            "Тренер не подключён. Настрой связь в разделе «Обмен»."
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        if (history.isEmpty()) {
                            Text(historyUnavailableMessage, color = LocalPalette.current.muted)
                        } else {
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = dialogMaxHeight * 0.38f)) {
                                items(history, key = { it.id }) { session ->
                                    val isSelected = session.id == selectedSessionId
                                    Card(
                                        onClick = { selectedSessionId = session.id },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                LocalPalette.current.surface
                                            },
                                        ),
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalAlignment = Alignment.Start,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                session.planName,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                "${date(requireNotNull(session.endedAt))}${if (isSelected) " · Выбрана" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    LocalPalette.current.muted
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            enabled = selected != null && route != null && !working,
                            onClick = {
                                selected?.let(::submitReport)
                                choosingReport = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Отправить тренеру") }
                        OutlinedButton(
                            enabled = selected != null && !working,
                            onClick = {
                                selected?.let(::shareReport)
                                choosingReport = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Поделиться отчётом") }
                        TextButton(onClick = { choosingReport = false }, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
                    }
                }
            }
        }
    }
}
