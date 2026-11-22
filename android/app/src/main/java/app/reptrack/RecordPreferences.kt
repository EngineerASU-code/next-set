package app.reptrack

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Stable
internal class RecordPreferences(
    initialSelectedNames: Set<String>,
    private val persist: (Set<String>) -> Unit,
) {
    var selectedNames by mutableStateOf(initialSelectedNames.toSet())
        private set

    fun toggle(exerciseName: String) {
        if (exerciseName.isBlank()) return
        selectedNames = if (exerciseName in selectedNames) selectedNames - exerciseName else selectedNames + exerciseName
        persist(selectedNames)
    }
}

@Composable
internal fun rememberRecordPreferences(profileId: String): RecordPreferences {
    val context = LocalContext.current.applicationContext
    return remember(context, profileId) {
        val preferences = context.getSharedPreferences("record_preferences", Context.MODE_PRIVATE)
        val key = "selected_names:$profileId"
        RecordPreferences(preferences.getStringSet(key, emptySet()).orEmpty().toSet()) { names ->
            preferences.edit().putStringSet(key, names.toSet()).apply()
        }
    }
}
