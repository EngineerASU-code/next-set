package app.reptrack

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun Modifier.switchOnSwipe(enabled: Boolean = true, onStep: (Int) -> Unit): Modifier {
    val currentStep by rememberUpdatedState(onStep)
    if (!enabled) return this
    return pointerInput(Unit) {
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = {
                if (abs(distance) >= 48.dp.toPx()) currentStep(if (distance < 0f) 1 else -1)
            },
            onHorizontalDrag = { _, delta -> distance += delta },
        )
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))
private val weekdays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
internal fun WorkoutCalendar(
    history: List<TrainingSession>,
    scheduled: (LocalDate) -> String?,
    initialMonth: YearMonth? = null,
    onDaySelected: ((LocalDate?) -> Unit)? = null,
) {
    val palette = LocalPalette.current
    val zone = ZoneId.systemDefault()
    val currentMonth = YearMonth.now(zone)
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val month = selectedMonth?.let(YearMonth::parse) ?: initialMonth ?: currentMonth
    var selectedDay by rememberSaveable { mutableStateOf<String?>(null) }
    val dayDetails = selectedDay?.let(LocalDate::parse)?.takeIf { YearMonth.from(it) == month }
    val sessionsByDay = remember(history, month, zone) {
        history.asSequence()
            .filter { it.status == SessionStatus.COMPLETED }
            .filter { YearMonth.from(it.workoutDate()) == month }
            .groupBy { it.workoutDate().dayOfMonth }
    }
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weekCount = (offset + month.lengthOfMonth() + 6) / 7
    Card(
        modifier = Modifier.testTag("workout-calendar"),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Календарь тренировок", color = palette.text, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedMonth = month.minusMonths(1).toString(); selectedDay = null; onDaySelected?.invoke(null) }, modifier = Modifier.semantics {
                    contentDescription = "Предыдущий месяц"
                }) { Text("‹", style = MaterialTheme.typography.headlineSmall) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        month.format(monthFormat).replaceFirstChar { it.titlecase() },
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(
                    onClick = { selectedMonth = month.plusMonths(1).toString(); selectedDay = null; onDaySelected?.invoke(null) },
                    modifier = Modifier.semantics { contentDescription = "Следующий месяц" },
                ) { Text("›", style = MaterialTheme.typography.headlineSmall) }
            }
            Row(Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(day, color = palette.muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            repeat(weekCount) { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { weekday ->
                        val day = week * 7 + weekday - offset + 1
                        val dayDate = if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
                        val completed = sessionsByDay[day].orEmpty().size
                        val planned = dayDate?.let(scheduled)
                        val marked = completed > 0 || planned != null
                        val cell = if (dayDate != null) {
                            Modifier.clickable {
                                selectedDay = dayDate.toString()
                                onDaySelected?.invoke(dayDate)
                            }.semantics {
                                contentDescription = listOfNotNull(dayDate.toString(), planned, if (completed > 0) "Выполнено: $completed" else null)
                                    .joinToString(". ")
                            }
                        } else {
                            Modifier
                        }
                        Box(Modifier.weight(1f).heightIn(min = 42.dp).then(cell), contentAlignment = Alignment.Center) {
                            if (dayDate != null) {
                                Text(
                                    day.toString(),
                                    Modifier.background(
                                        when {
                                            dayDate == dayDetails || completed > 0 -> palette.accent.copy(alpha = .24f)
                                            planned != null -> palette.secondary.copy(alpha = .16f)
                                            else -> Color.Transparent
                                        },
                                        CircleShape,
                                    ).padding(horizontal = 6.dp, vertical = 4.dp),
                                    color = if (marked) palette.secondary else palette.text,
                                    fontWeight = if (marked) FontWeight.Bold else FontWeight.Normal,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
            if (dayDetails == null && onDaySelected == null) {
                Text(
                    "Выполнено за месяц: ${sessionsByDay.values.sumOf { it.size }}",
                    color = palette.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else if (dayDetails != null) {
                val completed = sessionsByDay[dayDetails.dayOfMonth].orEmpty()
                scheduled(dayDetails)?.let { Text("План · $it", color = palette.secondary) }
                completed.forEach { Text("Выполнено · ${it.planName}", color = palette.text) }
                if (completed.isEmpty() && scheduled(dayDetails) == null) Text("Тренировок на эту дату нет", color = palette.muted)
            }
        }
    }
}
