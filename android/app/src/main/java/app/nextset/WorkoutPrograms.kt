package app.nextset

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal enum class WorkoutRepeat(val label: String) {
    ONCE("Без повтора"),
    WEEKLY("Каждую неделю"),
    MONTHLY("Каждый месяц"),
}

internal data class WorkoutProgram(
    val id: String,
    val name: String,
    val days: Map<LocalDate, String> = emptyMap(),
    val templateIds: List<String> = days.toSortedMap().values.distinct(),
    val from: LocalDate? = null,
    val through: LocalDate? = null,
    val repeat: WorkoutRepeat = WorkoutRepeat.ONCE,
    val weekdays: Map<String, Int> = emptyMap(),
) {
    private fun slot(day: LocalDate): Int = when (repeat) {
        WorkoutRepeat.ONCE -> 0
        WorkoutRepeat.WEEKLY -> day.dayOfWeek.value
        WorkoutRepeat.MONTHLY -> day.dayOfMonth
    }

    private fun sameSlot(first: LocalDate, second: LocalDate): Boolean =
        if (repeat == WorkoutRepeat.ONCE) first == second else slot(first) == slot(second)

    private val repeatedDays = days.toSortedMap().entries.associate { (day, id) -> slot(day) to id }

    fun includes(day: LocalDate): Boolean = (from == null || day >= from) && (through == null || day <= through)

    fun workoutOn(day: LocalDate): String? = when {
        !includes(day) -> null
        else -> workoutIdsOn(day).firstOrNull()
    }

    fun workoutIdsOn(day: LocalDate): List<String> {
        if (!includes(day)) return emptyList()
        if (repeat == WorkoutRepeat.ONCE) return listOfNotNull(days[day])
        if (repeat == WorkoutRepeat.MONTHLY) return listOfNotNull(repeatedDays[slot(day)])
        if (weekdays.isEmpty()) {
            return days.toSortedMap().entries
                .filter { it.key.dayOfWeek == day.dayOfWeek }
                .sortedBy { templateIds.indexOf(it.value).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
                .map { it.value }
        }
        val assignedWeekdays = weekdays
        return templateIds.filter { assignedWeekdays[it] == day.dayOfWeek.value }
    }

    fun scheduleWeekdays(): Map<String, Int> = if (weekdays.isNotEmpty()) {
        weekdays
    } else {
        days.toSortedMap().entries.associate { it.value to it.key.dayOfWeek.value }
    }

    fun assignWeekday(templateId: String, weekday: DayOfWeek): WorkoutProgram = copy(
        days = emptyMap(),
        repeat = WorkoutRepeat.WEEKLY,
        weekdays = scheduleWeekdays() + (templateId to weekday.value),
    )

    fun assign(day: LocalDate, templateId: String?): WorkoutProgram {
        val others = days.filterKeys { !sameSlot(it, day) }
        return copy(days = if (templateId == null) others else others + (day to templateId))
    }

    fun canApprove(available: Set<String>): Boolean {
        val start = from ?: return false
        val end = through ?: return false
        if (end < start) return false
        if (repeat == WorkoutRepeat.WEEKLY && templateIds.isNotEmpty()) {
            val schedule = scheduleWeekdays()
            return templateIds.all { it in available && schedule[it]?.let { day -> day in 1..7 } == true } &&
                templateIds.any { id ->
                    val weekday = schedule[id]
                    (0L..6L).asSequence().map(start::plusDays)
                        .takeWhile { it <= end }
                        .any { it.dayOfWeek.value == weekday }
                }
        }
        // Every possible recurrence slot is encountered within 61 consecutive days.
        return generateSequence(start) { if (it < end) it.plusDays(1) else null }.take(61).any { workoutOn(it) in available } ||
            (repeat == WorkoutRepeat.ONCE && days.any { (day, id) -> includes(day) && id in available })
    }

    fun moveTemplate(index: Int, offset: Int): WorkoutProgram = copy(
        templateIds = templateIds.toMutableList().apply { add(index + offset, removeAt(index)) },
    )

    fun removeTemplate(id: String): WorkoutProgram = copy(
        templateIds = templateIds - id,
        days = days.filterValues { it != id },
        weekdays = weekdays - id,
    )
}

internal class WorkoutPrograms(context: Context, profileId: String) {
    private val prefs = context.getSharedPreferences("workout_programs", Context.MODE_PRIVATE)
    private val key = "programs_$profileId"
    private val root = runCatching { JSONObject(prefs.getString(key, "{}").orEmpty()) }.getOrDefault(JSONObject())
    var programs by mutableStateOf(readPrograms())
        private set
    private var approved by mutableStateOf(
        root.optJSONObject("approved")?.let(::readProgram)
            ?: programs.firstOrNull { it.id == root.optString("active") && it.days.isNotEmpty() },
    )
    val activeId get() = approved?.id
    val active get() = approved

    fun save(program: WorkoutProgram) {
        programs = if (programs.any { it.id == program.id }) {
            programs.map { if (it.id == program.id) program else it }
        } else {
            programs + program
        }
        persist()
    }

    fun delete(program: WorkoutProgram) {
        programs = programs.filterNot { it.id == program.id }
        if (approved?.id == program.id) approved = null
        persist()
    }

    fun approve(program: WorkoutProgram) {
        programs = programs.map { if (it.id == program.id) program else it }
        approved = program
        persist()
    }

    fun workoutIdsOn(day: LocalDate): List<String> = approved?.workoutIdsOn(day).orEmpty()

    private fun persist() {
        val data = JSONObject().put("items", JSONArray(programs.map(::writeProgram)))
        approved?.let { data.put("approved", writeProgram(it)) }
        prefs.edit().putString(key, data.toString()).apply()
    }

    private fun writeProgram(program: WorkoutProgram): JSONObject {
        val days = JSONObject()
        program.days.forEach { (day, template) -> days.put(day.toString(), template) }
        return JSONObject().put("id", program.id).put("name", program.name)
            .put("days", days).put("templates", JSONArray(program.templateIds))
            .put("weekdays", JSONObject().apply { program.weekdays.forEach { (id, day) -> put(id, day) } })
            .put("from", program.from?.toString()).put("through", program.through?.toString())
            .put("repeat", program.repeat.name)
    }

    private fun readPrograms(): List<WorkoutProgram> = buildList {
        val items = root.optJSONArray("items") ?: return@buildList
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            readProgram(item)?.let { add(it) }
        }
    }

    private fun readProgram(item: JSONObject): WorkoutProgram? {
        val id = item.optString("id").takeIf(String::isNotBlank) ?: return null
        val days = item.optJSONObject("days") ?: JSONObject()
        val assignments = days.keys().asSequence().mapNotNull { date ->
            runCatching { LocalDate.parse(date) to days.getString(date) }.getOrNull()
        }.toMap()
        val templateIds = item.optJSONArray("templates")?.let { saved ->
            (0 until saved.length()).mapNotNull { saved.optString(it).takeIf(String::isNotBlank) }.distinct()
        } ?: assignments.toSortedMap().values.distinct()
        val weekdays = item.optJSONObject("weekdays")?.let { saved ->
            saved.keys().asSequence().mapNotNull { id ->
                runCatching { id to saved.getInt(id) }.getOrNull()?.takeIf { it.second in 1..7 }
            }.toMap()
        }.orEmpty()
        val repeating = runCatching { WorkoutRepeat.valueOf(item.optString("repeat")) }.getOrDefault(WorkoutRepeat.ONCE)
        return WorkoutProgram(
            id,
            item.optString("name"),
            assignments,
            templateIds,
            parseProgramDate(item.optString("from")),
            parseProgramDate(item.optString("through")),
            repeating,
            weekdays,
        )
    }
}

private fun parseProgramDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

@Composable
internal fun rememberWorkoutPrograms(profileId: String): WorkoutPrograms {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context, profileId) { WorkoutPrograms(context, profileId) }
}

internal fun TrainingSession.workoutDate(): LocalDate =
    Instant.ofEpochMilli(endedAt ?: startedAt).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun TrainingSession.completionPercent(): Int? {
    val total = exercises.sumOf { exercise -> exercise.sets.count { it.kind == SetKind.WORK } }
    return if (total == 0) null else ((completedSets * 100.0 / total) + 0.5).toInt()
}

private fun weekdayLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Понедельник"
    DayOfWeek.TUESDAY -> "Вторник"
    DayOfWeek.WEDNESDAY -> "Среда"
    DayOfWeek.THURSDAY -> "Четверг"
    DayOfWeek.FRIDAY -> "Пятница"
    DayOfWeek.SATURDAY -> "Суббота"
    DayOfWeek.SUNDAY -> "Воскресенье"
}

@Composable
internal fun WorkoutProgramScreen(
    store: WorkoutPrograms,
    state: DiarySnapshot,
    today: LocalDate,
    modifier: Modifier,
    editTemplates: () -> Unit,
) {
    var programId by rememberSaveable { mutableStateOf<String?>(null) }
    var showName by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    val selected = store.programs.firstOrNull { it.id == programId }
    val templates = state.plans.associateBy { it.id }
    val usableTemplateIds = state.plans.filter { it.exercises.isNotEmpty() }.mapTo(mutableSetOf()) { it.id }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    fun pickDate(initial: LocalDate, minimum: LocalDate, onPick: (LocalDate) -> Unit) {
        val date = initial.coerceAtLeast(minimum)
        DatePickerDialog(
            context,
            { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
            date.year,
            date.monthValue - 1,
            date.dayOfMonth,
        ).apply {
            datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.show()
    }

    ScreenColumn(modifier) {
        Text("План", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(
            onClick = {
                editing = false
                name = ""
                showName = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Создать программу") }
        if (store.programs.isEmpty()) {
            Text("Создайте программу, чтобы составить расписание тренировок.", color = LocalPalette.current.muted)
        }
        store.programs.forEach { program ->
            key(program.id) {
                val expanded = program.id == selected?.id
                val activeSchedule = store.active?.takeIf { it.id == program.id }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = LocalPalette.current.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(onClickLabel = if (expanded) "Свернуть программу" else "Раскрыть программу") {
                                programId = if (expanded) null else program.id
                            }
                            .semantics { stateDescription = if (expanded) "Развёрнута" else "Свёрнута" }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(program.name, style = MaterialTheme.typography.titleMedium)
                            if (activeSchedule != null) {
                                Text(
                                    if (activeSchedule.through?.isBefore(today) == true) {
                                        "Срок плана истёк"
                                    } else {
                                        "Действующая программа"
                                    },
                                    color = LocalPalette.current.secondary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        DownChevron(Modifier.rotate(if (expanded) 180f else 0f))
                    }
                    if (expanded) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val approvalProgram = program.copy(
                                days = emptyMap(),
                                repeat = WorkoutRepeat.WEEKLY,
                                weekdays = program.scheduleWeekdays(),
                            )
                            val canApprove = approvalProgram.canApprove(usableTemplateIds)
                            val assignedWeekdays = program.scheduleWeekdays()
                            val isExpired = program.through?.isBefore(today) == true
                            val approvalIssue = when {
                                program.templateIds.isEmpty() -> "Добавьте в программу хотя бы одну тренировку из Зала."
                                program.templateIds.any { it !in templates } ->
                                    "Один или несколько шаблонов удалены. Удалите их из программы или добавьте заново."
                                program.templateIds.any { templates[it]?.exercises.isNullOrEmpty() } ->
                                    "Добавьте упражнения в каждый шаблон, чтобы утвердить план."
                                program.templateIds.any { assignedWeekdays[it] == null } ->
                                    "Выберите день недели для каждой тренировки."
                                program.from == null -> "Укажите дату начала расписания."
                                program.through == null -> "Укажите дату окончания расписания."
                                program.from.isBefore(today) && program != store.active ->
                                    "Выберите дату начала не раньше сегодняшнего дня."
                                program.through.isBefore(program.from) ->
                                    "Дата окончания не может быть раньше даты начала."
                                isExpired -> "Дата окончания уже прошла. Выберите сегодня или более позднюю дату."
                                !canApprove -> "Период должен включать хотя бы один назначенный день недели."
                                else -> null
                            }
                            var programActionsExpanded by remember { mutableStateOf(false) }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Тренировки",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Box {
                                    IconButton(onClick = { programActionsExpanded = true }) {
                                        Text("⋮", Modifier.semantics { contentDescription = "Действия с программой" })
                                    }
                                    DropdownMenu(
                                        expanded = programActionsExpanded,
                                        onDismissRequest = { programActionsExpanded = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Изменить имя") },
                                            onClick = {
                                                editing = true
                                                name = program.name
                                                showName = true
                                                programActionsExpanded = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Удалить программу") },
                                            onClick = {
                                                showDelete = true
                                                programActionsExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                            program.templateIds.forEachIndexed { index, id ->
                                key(id) {
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            templates[id]?.name ?: "Шаблон удалён",
                                            modifier = Modifier.padding(top = 8.dp),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            var weekdayMenu by remember(program.id, id) { mutableStateOf(false) }
                                            Box {
                                                TextButton(onClick = { weekdayMenu = true }) {
                                                    val weekday = assignedWeekdays[id]?.let { DayOfWeek.of(it) }
                                                    Text(weekday?.let(::weekdayLabel) ?: "Выбрать день")
                                                }
                                                DropdownMenu(expanded = weekdayMenu, onDismissRequest = { weekdayMenu = false }) {
                                                    DayOfWeek.values().forEach { weekday ->
                                                        DropdownMenuItem(
                                                            text = { Text(weekdayLabel(weekday)) },
                                                            onClick = {
                                                                store.save(program.assignWeekday(id, weekday))
                                                                weekdayMenu = false
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                            var menu by remember(program.id, id) { mutableStateOf(false) }
                                            Box {
                                                TextButton(onClick = { menu = true }) { Text("Действия") }
                                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                                    DropdownMenuItem(text = { Text("Выше") }, enabled = index > 0, onClick = {
                                                        store.save(program.moveTemplate(index, -1))
                                                        menu = false
                                                    })
                                                    DropdownMenuItem(
                                                        text = { Text("Ниже") },
                                                        enabled = index < program.templateIds.lastIndex,
                                                        onClick = {
                                                            store.save(program.moveTemplate(index, 1))
                                                            menu = false
                                                        },
                                                    )
                                                    DropdownMenuItem(text = { Text("Убрать из программы") }, onClick = {
                                                        store.save(program.removeTemplate(id))
                                                        menu = false
                                                    })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = if (templates.isEmpty()) editTemplates else ({ showTemplates = true }),
                                enabled = templates.isEmpty() || templates.keys.any { it !in program.templateIds },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (templates.isEmpty()) "Создать шаблон в Зале" else "Добавить тренировку") }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Расписание", style = MaterialTheme.typography.titleMedium)
                            val selectedStart = program.from ?: today
                            val earliestEnd = selectedStart.coerceAtLeast(today)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        pickDate(selectedStart, today) { start ->
                                            val end = program.through?.takeIf { it >= start }
                                            store.save(program.copy(from = start, through = end))
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        "Начало\n${program.from?.format(dateFormat) ?: "Выбрать"}",
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        pickDate(program.through ?: earliestEnd, earliestEnd) { end ->
                                            store.save(program.copy(through = end))
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        "Конец\n${program.through?.format(dateFormat) ?: "Выбрать"}",
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            if (program == store.active && isExpired) {
                                Text(
                                    "Срок плана истёк. Выберите новую дату окончания, чтобы утвердить его снова.",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else if (approvalIssue != null) {
                                Text(
                                    approvalIssue,
                                    color = if (isExpired) MaterialTheme.colorScheme.error else LocalPalette.current.muted,
                                )
                            } else if (program != store.active) {
                                Text(
                                    "После утверждения тренировки появятся на главной и в календарях.",
                                    color = LocalPalette.current.muted,
                                )
                            }
                            Button(
                                onClick = { store.approve(approvalProgram) },
                                enabled = program != store.active && approvalIssue == null,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (program == store.active) "План действует" else "Сделать план действующим") }
                        }
                    }
                }
            }
        }
    }
    if (showDelete && selected != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Удалить «${selected.name}»?") },
            text = { Text("Расписание этой программы будет удалено. История тренировок сохранится.") },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(selected)
                    programId = null
                    showDelete = false
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Отмена") } },
        )
    }
    if (showName) {
        AlertDialog(
            onDismissRequest = { showName = false },
            title = { Text(if (editing) "Переименовать программу" else "Новая программа") },
            text = { OutlinedTextField(name, { name = it.take(48) }, label = { Text("Название") }, singleLine = true) },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    val program = if (editing && selected != null) {
                        selected.copy(name = name.trim())
                    } else {
                        WorkoutProgram(UUID.randomUUID().toString(), name.trim())
                    }
                    store.save(program)
                    programId = program.id
                    showName = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showName = false }) { Text("Отмена") } },
        )
    }
    if (showTemplates && selected != null) {
        val options = state.plans.filterNot { it.id in selected.templateIds }
        val close = { showTemplates = false }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Добавить из Зала") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(options.size) { index ->
                        val template = options[index]
                        TextButton(onClick = {
                            store.save(selected.copy(templateIds = selected.templateIds + template.id))
                            close()
                        }, modifier = Modifier.fillMaxWidth()) { Text(template.name) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("Отмена") } },
        )
    }
}
