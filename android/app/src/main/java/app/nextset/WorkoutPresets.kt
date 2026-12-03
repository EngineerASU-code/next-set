package app.nextset

import app.nextset.ExerciseMuscleGroup.ABS
import app.nextset.ExerciseMuscleGroup.BICEPS
import app.nextset.ExerciseMuscleGroup.CALVES
import app.nextset.ExerciseMuscleGroup.CHEST
import app.nextset.ExerciseMuscleGroup.FOREARMS
import app.nextset.ExerciseMuscleGroup.GLUTES
import app.nextset.ExerciseMuscleGroup.HAMSTRINGS
import app.nextset.ExerciseMuscleGroup.LATS
import app.nextset.ExerciseMuscleGroup.LOWER_BACK
import app.nextset.ExerciseMuscleGroup.QUADRICEPS
import app.nextset.ExerciseMuscleGroup.SHOULDERS
import app.nextset.ExerciseMuscleGroup.TRAPS
import app.nextset.ExerciseMuscleGroup.TRICEPS

internal val ExerciseMuscleGroup.presetLabel: String
    get() = when (this) {
        LATS -> "Спина"
        HAMSTRINGS -> "Задняя поверхность бедра"
        else -> compactLabel
    }

private val catalogById = exerciseCatalog.associateBy { it.id }

internal val workoutPresetsByGroup = mapOf(
    CHEST to preset(
        CHEST,
        10,
        "chest-barbell-bench",
        "chest-dumbbell-incline",
        "chest-machine-press",
        "chest-cable-fly",
        "chest-pushup",
    ),
    LATS to preset(
        LATS,
        10,
        "lats-pullup",
        "back-barbell-row",
        "lats-one-arm-row",
        "lats-seated-cable-row",
        "lats-straight-arm-pulldown",
    ),
    SHOULDERS to preset(
        SHOULDERS,
        10,
        "shoulder-overhead-press",
        "shoulder-dumbbell-press",
        "shoulder-lateral-raise",
        "shoulder-rear-delt-fly",
        "shoulder-face-pull",
    ),
    TRAPS to preset(
        TRAPS,
        12,
        "back-shrug",
        "back-shrug-barbell",
        "back-shrug-cable",
        "back-chest-supported-row",
        "shoulder-face-pull",
    ),
    BICEPS to preset(
        BICEPS,
        10,
        "biceps-barbell-curl",
        "biceps-hammer-curl",
        "biceps-preacher-curl",
        "biceps-concentration-curl",
        "biceps-cable-curl",
    ),
    TRICEPS to preset(
        TRICEPS,
        10,
        "triceps-close-bench",
        "triceps-skullcrusher",
        "triceps-cable-pushdown",
        "triceps-rope-overhead",
        "triceps-kickback",
    ),
    FOREARMS to preset(
        FOREARMS,
        12,
        "forearms-reverse-curl",
        "forearms-wrist-curl",
        "forearms-reverse-wrist-curl",
        "forearms-wrist-flexion-cable",
        "forearms-wrist-extension-cable",
    ),
    QUADRICEPS to preset(
        QUADRICEPS,
        10,
        "quads-back-squat",
        "quads-leg-press",
        "quads-split-squat",
        "quads-step-down",
        "quads-leg-extension",
    ),
    HAMSTRINGS to preset(
        HAMSTRINGS,
        10,
        "hamstrings-romanian-deadlift",
        "hamstrings-single-leg-rdl",
        "hamstrings-leg-curl",
        "hamstrings-seated-curl",
        "hamstrings-slider-curl",
    ),
    GLUTES to preset(
        GLUTES,
        12,
        "glutes-hip-thrust",
        "glutes-reverse-lunge",
        "glutes-step-up",
        "glutes-cable-kickback",
        "glutes-hip-abduction",
    ),
    CALVES to preset(
        CALVES,
        12,
        "calves-standing-raise",
        "calves-seated-raise",
        "calves-leg-press-raise",
        "calves-single-leg-raise",
        "calves-stair-raise",
    ),
    ABS to preset(
        ABS,
        12,
        "core-cable-crunch",
        "core-dead-bug",
        "core-bird-dog",
        "core-plank",
        "core-side-plank",
    ),
    LOWER_BACK to preset(
        LOWER_BACK,
        10,
        "lowerback-back-extension",
        "lowerback-ghd-hip-extension",
        "lowerback-cobra-extension",
        "lowerback-superman",
        "core-bird-dog",
    ),
)

// Stable IDs bind built-in routines to the same technique, anatomy and artwork as the catalog.
private fun preset(group: ExerciseMuscleGroup, reps: Int, vararg exerciseIds: String) = TrainingPlan(
    id = "",
    name = group.presetLabel,
    position = 0,
    inCycle = false,
    exercises = exerciseIds.map { id ->
        PlanExercise(
            id = "",
            name = catalogById.getValue(id).name,
            plannedSets = 3,
            targetReps = reps.toString(),
            restSeconds = 90,
        )
    },
)
