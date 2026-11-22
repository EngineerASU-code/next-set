package app.reptrack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogDataTest {
    @Test
    fun readyWorkoutsHaveThreeDistinctCatalogBackedOptionsPerGroup() {
        val allPrimaryGroups = mutableSetOf<ExerciseMuscleGroup>()
        assertEquals(ExerciseMuscleGroup.entries.toSet() - ExerciseMuscleGroup.MIDDLE_BACK, workoutPresetsByGroup.keys)
        workoutPresetsByGroup.forEach { (group, presets) ->
            assertEquals(3, presets.size)
            assertEquals(3, presets.map { preset -> preset.exercises.map { it.name }.toSet() }.distinct().size)
            presets.forEach { preset ->
                val entries = preset.exercises.map { exercise ->
                    assertTrue(exercise.plannedSets > 0)
                    assertTrue(requireNotNull(exercise.targetReps.toIntOrNull()) > 0)
                    requireNotNull(exerciseCatalogEntryForName(exercise.name)).also { assertEquals(it.name, exercise.name) }
                }
                assertTrue(entries.any { group in it.primaryMuscles })
                allPrimaryGroups.addAll(entries.flatMap { it.primaryMuscles })
            }
        }
        assertEquals(ExerciseMuscleGroup.entries.toSet(), allPrimaryGroups)
        assertEquals("glutes-conventional-deadlift", exerciseCatalogEntryForName("Становая тяга")?.id)
    }

    @Test
    fun catalogEntriesAreCompleteUniqueAndCoverAllMuscleGroups() {
        assertTrue(exerciseCatalog.size >= 120)
        assertEquals(exerciseCatalog.size, exerciseCatalog.map { it.id }.toSet().size)
        assertEquals(exerciseCatalog.map { it.id }.toSet(), exerciseCatalogArtworkById.keys)
        assertEquals(ExerciseMuscleGroup.entries.toSet(), exerciseCatalog.flatMap { it.primaryMuscles }.toSet())

        exerciseCatalog.forEach { exercise ->
            assertFalse(exercise.id.isBlank())
            assertFalse(exercise.name.isBlank())
            assertTrue(exercise.aliases.isNotEmpty() && exercise.aliases.all(String::isNotBlank))
            assertTrue(exercise.primaryMuscles.isNotEmpty())
            assertFalse(exercise.equipment.isBlank())
            assertFalse(exercise.setup.isBlank())
            assertTrue(exercise.steps.size >= 2 && exercise.steps.all(String::isNotBlank))
            assertFalse(exercise.breathing.isBlank())
            assertTrue(exercise.commonMistakes.isNotEmpty() && exercise.commonMistakes.all(String::isNotBlank))
            assertFalse(exercise.safetyNotes.isBlank())
            assertFalse(exercise.artKey.isBlank())
            assertFalse(exercise.artKey == "fallback.transparent")
        }
    }

    @Test
    fun catalogResolvesNamesAndAliasesAndPlanSummariesUseOnlyPrimaryGroups() {
        exerciseCatalog.forEach { entry ->
            assertEquals(entry.id, exerciseCatalogEntryForName(entry.name)?.id)
        }

        val bench = requireNotNull(exerciseCatalogEntryForName("жим лёжа со штангой"))
        assertEquals("chest-barbell-bench", bench.id)

        val pushGroups = targetMuscleGroupsForExercises(
            listOf("Жим штанги лёжа", "Жим гантелей лёжа", "Сведение рук в кроссовере"),
        )
        assertEquals(listOf(ExerciseMuscleGroup.CHEST), pushGroups)
        assertFalse(ExerciseMuscleGroup.LATS in pushGroups)
        assertFalse(ExerciseMuscleGroup.QUADRICEPS in pushGroups)
    }
}
