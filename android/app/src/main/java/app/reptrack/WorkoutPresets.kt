package app.reptrack

import app.reptrack.ExerciseMuscleGroup.ABS
import app.reptrack.ExerciseMuscleGroup.BICEPS
import app.reptrack.ExerciseMuscleGroup.CALVES
import app.reptrack.ExerciseMuscleGroup.CHEST
import app.reptrack.ExerciseMuscleGroup.FOREARMS
import app.reptrack.ExerciseMuscleGroup.GLUTES
import app.reptrack.ExerciseMuscleGroup.HAMSTRINGS
import app.reptrack.ExerciseMuscleGroup.LATS
import app.reptrack.ExerciseMuscleGroup.LOWER_BACK
import app.reptrack.ExerciseMuscleGroup.QUADRICEPS
import app.reptrack.ExerciseMuscleGroup.SHOULDERS
import app.reptrack.ExerciseMuscleGroup.TRAPS
import app.reptrack.ExerciseMuscleGroup.TRICEPS

internal val ExerciseMuscleGroup.presetLabel: String
    get() = when (this) {
        LATS -> "Спина"
        HAMSTRINGS -> "Задняя поверхность бедра"
        else -> compactLabel
    }

private val catalogById = exerciseCatalog.associateBy { it.id }

internal val workoutPresetsByGroup = mapOf(
    CHEST to listOf(
        preset(CHEST, "Жимы со штангой", 8, "chest-barbell-bench", "chest-incline-bench", "chest-cable-fly"),
        preset(CHEST, "Гантели", 10, "chest-dumbbell-incline", "chest-dumbbell-bench", "chest-floor-press"),
        preset(CHEST, "Тренажёры и отжимания", 12, "chest-machine-press", "chest-pec-deck", "chest-pushup"),
    ),
    LATS to listOf(
        preset(LATS, "Подтягивания и тяга", 8, "lats-pullup", "back-barbell-row"),
        preset(LATS, "Блоки", 10, "lats-neutral-pulldown", "lats-seated-cable-row", "lats-straight-arm-pulldown"),
        preset(LATS, "Гантели и резинка", 12, "back-chest-supported-row", "lats-one-arm-row", "back-band-pull-apart"),
    ),
    SHOULDERS to listOf(
        preset(SHOULDERS, "Жим стоя", 8, "shoulder-overhead-press", "shoulder-lateral-raise", "shoulder-rear-delt-fly"),
        preset(SHOULDERS, "Гантели сидя", 10, "shoulder-dumbbell-press", "shoulder-lateral-raise", "shoulder-face-pull"),
        preset(SHOULDERS, "Тренажёр и блок", 12, "shoulder-machine-press", "shoulder-cable-lateral", "shoulder-face-pull"),
    ),
    TRAPS to listOf(
        preset(TRAPS, "Гантели", 12, "back-shrug", "back-chest-supported-row"),
        preset(TRAPS, "Шраги и тяга Т-грифа", 10, "back-tbar-row", "back-shrug"),
        preset(TRAPS, "Шраги и тяга каната", 15, "back-shrug", "shoulder-face-pull"),
    ),
    BICEPS to listOf(
        preset(BICEPS, "Штанга и гантели", 10, "biceps-barbell-curl", "biceps-hammer-curl"),
        preset(BICEPS, "С опорой", 12, "biceps-preacher-curl", "biceps-concentration-curl"),
        preset(BICEPS, "Блок и резинка", 12, "biceps-cable-curl", "biceps-band-curl", "biceps-cable-preacher"),
    ),
    TRICEPS to listOf(
        preset(TRICEPS, "Жим и EZ-гриф", 8, "triceps-close-bench", "triceps-skullcrusher"),
        preset(TRICEPS, "Разгибания на блоке", 12, "triceps-cable-pushdown", "triceps-rope-overhead"),
        preset(TRICEPS, "Гантель и отжимания", 10, "triceps-diamond-pushup-knees", "triceps-dumbbell-extension", "triceps-kickback"),
    ),
    FOREARMS to listOf(
        preset(FOREARMS, "Штанга и гантели", 12, "forearms-wrist-curl", "forearms-reverse-wrist-curl"),
        preset(FOREARMS, "Кисти на блоке", 15, "forearms-wrist-flexion-cable", "forearms-wrist-extension-cable"),
        preset(FOREARMS, "Обратный хват", 12, "forearms-reverse-curl", "forearms-reverse-wrist-curl", "forearms-wrist-flexion-cable"),
    ),
    QUADRICEPS to listOf(
        preset(QUADRICEPS, "Присед со штангой", 8, "quads-back-squat", "quads-split-squat"),
        preset(QUADRICEPS, "Тренажёры", 12, "quads-leg-press", "quads-hack-squat", "quads-leg-extension"),
        preset(QUADRICEPS, "Гантель и платформа", 10, "quads-goblet-squat", "quads-step-down"),
    ),
    HAMSTRINGS to listOf(
        preset(HAMSTRINGS, "Тяга со штангой", 8, "hamstrings-romanian-deadlift", "hamstrings-leg-curl"),
        preset(HAMSTRINGS, "Гантели и сгибания", 10, "hamstrings-dumbbell-rdl", "hamstrings-seated-curl"),
        preset(HAMSTRINGS, "Лента и скольжение", 12, "hamstrings-good-morning-band", "hamstrings-slider-curl"),
    ),
    GLUTES to listOf(
        preset(GLUTES, "Становая и мост", 8, "glutes-conventional-deadlift", "glutes-hip-thrust"),
        preset(GLUTES, "Тренажёр и блок", 12, "glutes-hip-abduction", "glutes-cable-kickback", "glutes-cable-pullthrough"),
        preset(GLUTES, "Дома", 12, "glutes-reverse-lunge", "glutes-single-leg-bridge", "glutes-lateral-band-walk"),
    ),
    CALVES to listOf(
        preset(CALVES, "Стоя и сидя", 12, "calves-standing-raise", "calves-seated-raise"),
        preset(CALVES, "Тренажёры", 15, "calves-leg-press-raise", "calves-donkey-machine"),
        preset(CALVES, "Одна нога и ступень", 12, "calves-single-leg-raise", "calves-stair-raise"),
    ),
    ABS to listOf(
        preset(ABS, "Блок и коврик", 12, "core-cable-crunch", "core-dead-bug"),
        preset(ABS, "Контроль корпуса", 10, "core-dead-bug", "core-bird-dog"),
        preset(ABS, "Блок и баланс", 10, "core-cable-crunch", "core-bird-dog"),
    ),
    LOWER_BACK to listOf(
        preset(LOWER_BACK, "Римский стул", 10, "lowerback-back-extension", "core-bird-dog"),
        preset(LOWER_BACK, "Разгибание на GHD", 10, "lowerback-ghd-hip-extension", "core-dead-bug"),
        preset(LOWER_BACK, "На коврике", 12, "lowerback-cobra-extension", "lowerback-superman"),
    ),
)

// Stable IDs bind built-in routines to the same technique, anatomy and artwork as the catalog.
private fun preset(group: ExerciseMuscleGroup, title: String, reps: Int, vararg exerciseIds: String) =
    TrainingPlan(
        id = "",
        name = "${group.presetLabel} · $title",
        position = 0,
        inCycle = false,
        exercises = exerciseIds.map { id ->
            PlanExercise(
                id = "",
                name = catalogById.getValue(id).name,
                plannedSets = 3,
                targetReps = reps.toString(),
                restSeconds = if (reps <= 8) 120 else 90,
            )
        },
    )
