package app.reptrack

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale

@Composable
internal fun DiaryPreferences(
    settings: DiarySettings,
    recordPreferences: RecordPreferences,
    recordExerciseNames: List<String>,
    vm: DiaryViewModel,
) {
    val palette = LocalPalette.current
    var editingRest by rememberSaveable { mutableStateOf(false) }
    var selectingRecordExercises by rememberSaveable { mutableStateOf(false) }
    var recordExerciseQuery by rememberSaveable { mutableStateOf("") }
    var rest by rememberSaveable { mutableStateOf("") }
    val recordExercises = (recordExerciseNames + recordPreferences.selectedNames)
        .filter(String::isNotBlank)
        .distinct()
        .sortedBy { it.lowercase(Locale.ROOT) }
    Card(colors = CardDefaults.cardColors(containerColor = palette.surface)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Единицы измерения", style = MaterialTheme.typography.titleMedium)
            Text("Вес", color = palette.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(settings.weightUnit == WeightUnit.KG, { vm.setWeightUnit(WeightUnit.KG) }, { Text("Килограммы") })
                FilterChip(settings.weightUnit == WeightUnit.LB, { vm.setWeightUnit(WeightUnit.LB) }, { Text("Фунты") })
            }
            Text("Длина и рост", color = palette.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(settings.lengthUnit == LengthUnit.CM, { vm.setLengthUnit(LengthUnit.CM) }, { Text("Сантиметры") })
                FilterChip(settings.lengthUnit == LengthUnit.FT_IN, { vm.setLengthUnit(LengthUnit.FT_IN) }, { Text("Футы и дюймы") })
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = palette.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Таймер отдыха", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = settings.restTimerEnabled, onCheckedChange = { vm.setRestTimerEnabled(it) })
            }
            if (settings.restTimerEnabled) {
                TextButton(onClick = {
                    rest = settings.defaultRestSeconds.toString()
                    editingRest = true
                }) { Text("По умолчанию · " + settings.defaultRestSeconds + " сек.") }
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = palette.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Упражнения для рекордов", style = MaterialTheme.typography.titleMedium)
            Text("Рекорды выбранных упражнений будут показаны на главной.", color = palette.muted)
            TextButton(onClick = {
                recordExerciseQuery = ""
                selectingRecordExercises = true
            }) {
                Text("Выбрано упражнений: ${recordPreferences.selectedNames.size} · Изменить")
            }
            if (recordPreferences.selectedNames.isEmpty()) {
                Text("Выберите упражнения для отображения личных рекордов.", color = palette.muted)
            }
        }
    }
    if (selectingRecordExercises) {
        val filteredExercises = recordExercises.filter { it.contains(recordExerciseQuery, ignoreCase = true) }
        Dialog(
            onDismissRequest = { selectingRecordExercises = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Card(
                Modifier.fillMaxWidth().fillMaxHeight(.85f).padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Упражнения для рекордов", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { selectingRecordExercises = false }) { Text("Готово") }
                    }
                    OutlinedTextField(
                        value = recordExerciseQuery,
                        onValueChange = { recordExerciseQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Поиск упражнений") },
                        singleLine = true,
                    )
                    if (filteredExercises.isEmpty()) {
                        Text("Упражнения не найдены.", color = palette.muted)
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(filteredExercises, key = { it }) { name ->
                                val selected = name in recordPreferences.selectedNames
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .toggleable(value = selected, role = Role.Checkbox) { recordPreferences.toggle(name) },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(checked = selected, onCheckedChange = null)
                                    Text(name, Modifier.weight(1f), color = palette.text)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = palette.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Цветовая схема", Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.titleMedium)
            DiaryTheme.entries.forEach { theme ->
                val selected = theme == settings.theme
                val preview = paletteFor(theme)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("theme-" + theme.name.lowercase(java.util.Locale.ROOT))
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { vm.setTheme(theme) }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(preview.accent, preview.secondary, preview.surface).forEach { color ->
                        Box(Modifier.size(14.dp).background(color, CircleShape))
                    }
                    Text(theme.title(), Modifier.weight(1f), color = palette.text)
                    if (selected) Text("✓", color = palette.secondary)
                }
            }
        }
    }
    if (editingRest) {
        val seconds = rest.toIntOrNull()
        AlertDialog(
            onDismissRequest = { editingRest = false },
            title = { Text("Длительность отдыха") },
            text = {
                OutlinedTextField(
                    rest, { rest = it.filter(Char::isDigit).take(3) },
                    label = { Text("Секунды, 5–900") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                Button(enabled = seconds != null && seconds in 5..900, onClick = {
                    seconds?.let(vm::setDefaultRestSeconds)
                    editingRest = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingRest = false }) { Text("Отмена") } },
        )
    }
}
