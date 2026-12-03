package app.nextset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogDataTest {
    @Test
    fun storedCatalogIdsResolveWithoutRenamingCustomExercises() {
        exerciseCatalog.forEach { entry ->
            assertEquals(entry, exerciseCatalogEntryForName(entry.id))
            assertEquals(entry.name, resolveStoredExerciseName(entry.id))
        }
        assertEquals("Мой вариант тяги", resolveStoredExerciseName("Мой вариант тяги"))
        assertEquals("Жим лёжа со штангой", resolveStoredExerciseName("Жим лёжа со штангой"))
    }

    @Test
    fun cableVariantsWithDifferentAttachmentsOrStancesUseTheirOwnIllustrations() {
        val variantIds = listOf(
            "lats-lat-pulldown" to "rope",
            "lats-seated-cable-row" to "rope",
            "lats-seated-cable-row" to "standing",
            "lats-seated-cable-row" to "half-kneeling",
            "lats-straight-arm-pulldown" to "rope",
            "triceps-cable-pushdown" to "rope",
        )

        for ((baseId, variantId) in variantIds) {
            val base = exerciseCatalog.single { it.id == baseId }
            val variant = exerciseCatalog.single { it.id == "$baseId-$variantId" }
            assertEquals(null, variant.illustratedExerciseName)
            assertFalse(variant.artKey == base.artKey)
        }
    }

    @Test
    fun specializedBenchVariantsUseTheirOwnIllustrations() {
        val bench = exerciseCatalog.single { it.id == "chest-barbell-bench" }
        val dumbbellBench = exerciseCatalog.single { it.id == "chest-dumbbell-bench" }
        val variants = listOf(
            "${bench.id}-decline",
            "${bench.id}-spoto",
            "${bench.id}-pin",
            "${dumbbellBench.id}-single",
            "${dumbbellBench.id}-squeeze",
        ).map { id ->
            exerciseCatalog.single { it.id == id }
        }
        assertEquals(7, (variants.map { it.artKey } + bench.artKey + dumbbellBench.artKey).toSet().size)
        assertTrue(variants.all { it.illustratedExerciseName == null })
    }

    @Test
    fun replacementsIncludeCatalogVariantsWithTheSamePrimaryMuscle() {
        val alternatives = exerciseCatalogReplacements("жим лёжа со штангой")
        assertTrue(alternatives.any { it.id == "chest-barbell-bench-spoto" })
        assertTrue(alternatives.all { ExerciseMuscleGroup.CHEST in it.primaryMuscles })
        assertFalse(alternatives.any { it.id == "chest-barbell-bench" || it.id == "triceps-close-bench" })
        assertTrue(exerciseCatalogReplacements("Самодельное упражнение").isEmpty())
    }

    @Test
    fun readyWorkoutsHaveFiveDistinctCatalogExercisesPerGroup() {
        val allPrimaryGroups = mutableSetOf<ExerciseMuscleGroup>()
        assertEquals(ExerciseMuscleGroup.entries.toSet() - ExerciseMuscleGroup.MIDDLE_BACK, workoutPresetsByGroup.keys)
        workoutPresetsByGroup.forEach { (group, preset) ->
            assertTrue(preset.exercises.size >= 5)
            assertEquals(preset.exercises.size, preset.exercises.map { it.name }.toSet().size)
            val entries = preset.exercises.map { exercise ->
                assertTrue(exercise.plannedSets > 0)
                assertTrue(requireNotNull(exercise.targetReps.toIntOrNull()) > 0)
                requireNotNull(exerciseCatalogEntryForName(exercise.name)).also { assertEquals(it.name, exercise.name) }
            }
            assertTrue(entries.any { group in it.primaryMuscles })
            if (group == ExerciseMuscleGroup.TRICEPS) {
                assertTrue(entries.all { group in it.primaryMuscles })
            }
            allPrimaryGroups.addAll(entries.flatMap { it.primaryMuscles })
        }
        assertEquals(ExerciseMuscleGroup.entries.toSet(), allPrimaryGroups)
        assertEquals("glutes-conventional-deadlift", exerciseCatalogEntryForName("Становая тяга")?.id)
    }

    @Test
    fun catalogEntriesAreCompleteUniqueAndCoverAllMuscleGroups() {
        assertTrue(exerciseCatalog.size >= 500)
        assertEquals(exerciseCatalog.size, exerciseCatalog.map { it.id }.toSet().size)
        assertEquals(exerciseCatalog.size, exerciseCatalog.map { normalizeExerciseCatalogLabel(it.name) }.toSet().size)
        assertEquals(exerciseCatalogArtworkById.values.toSet(), exerciseCatalog.map { it.artKey }.toSet())
        assertEquals(ExerciseMuscleGroup.entries.toSet(), exerciseCatalog.flatMap { it.primaryMuscles }.toSet())

        exerciseCatalog.forEach { exercise ->
            assertFalse(exercise.id.isBlank())
            assertFalse(exercise.name.isBlank())
            assertTrue(exercise.aliases.isNotEmpty() && exercise.aliases.all(String::isNotBlank))
            assertEquals(1, exercise.primaryMuscles.size)
            assertTrue(exercise.primaryMuscles.none { it in exercise.secondaryMuscles })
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
