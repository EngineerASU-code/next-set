package app.nextset

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object WorkoutReportCard {
    private const val width = 900
    private const val margin = 52f
    private const val contentWidth = width - 2 * margin
    private val white = 0xfff8f3ff.toInt()
    private val lavender = 0xffdfd2ff.toInt()
    private val gold = 0xffffdc8c.toInt()

    fun create(session: TrainingSession, athlete: String, unit: WeightUnit, history: List<TrainingSession>): ByteArray {
        val endedAt = requireNotNull(session.endedAt)
        val locale = Locale.forLanguageTag("ru")
        val dateTime = SimpleDateFormat("d MMM yyyy · HH:mm", locale).format(Date(endedAt))
        val duration = (endedAt - session.startedAt).coerceAtLeast(0) / 60_000
        val records = workoutWeightRecords(session, history).toMutableMap()
        val setPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lavender
            textSize = 31f
        }
        val exercises = session.exercises.mapNotNull { exercise ->
            val sets = exercise.sets.filter { it.done && !it.skipped && it.kind == SetKind.WORK }
            if (exercise.skipped || sets.isEmpty()) return@mapNotNull null
            var hasRecord = false
            val labels = sets.map { set ->
                val load = if (exercise.tracksLoad) parseFiniteWeight(set.weight)?.takeIf { it > 0 } else null
                val reps = set.reps.ifBlank { "—" }
                val record = load != null && load == records[exercise.name]
                if (record) {
                    records.remove(exercise.name)
                    hasRecord = true
                }
                val label = if (load == null) {
                    "$reps повт."
                } else {
                    val number = String.format(locale, "%.2f", fromKilograms(load, unit)).trimEnd('0').trimEnd(',')
                    "$number ${if (unit == WeightUnit.KG) "кг" else "lb"} × $reps"
                }
                if (record) "$label ★" else label
            }
            val lines = wrapSets(labels, setPaint)
            val recordLabel = labels.firstOrNull { it.endsWith(" ★") }
            if (recordLabel != null && lines.none { it.contains(recordLabel) }) {
                return@mapNotNull ExerciseRow(exercise.name, lines + recordLabel, hasRecord)
            }
            ExerciseRow(exercise.name, lines, hasRecord)
        }
        val visible = exercises.take(7)
        val height = 276 + maxOf(75, visible.sumOf { 58 + it.lines.size * 43 }) + 75
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawBackground(canvas, height.toFloat())
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
            fun line(value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false, maxWidth: Float = contentWidth) {
                paint.textSize = size
                paint.color = color
                paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                val text = value.replace(Regex("\\s+"), " ").trim()
                canvas.drawText(TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString(), x, y, paint)
            }
            line("Next Set", margin, 58f, 27f, lavender, true)
            line(session.planName, margin, 123f, 53f, white, true)
            line(athlete.ifBlank { "Спортсмен" }, margin, 174f, 33f, white)
            line("$dateTime · $duration мин", margin, 216f, 29f, lavender)

            var y = 276f
            visible.forEach { row ->
                val badgeWidth = if (row.record) 225f else 0f
                line(row.name, margin, y, 35f, white, true, contentWidth - badgeWidth)
                if (row.record) line("★ РЕКОРД ВЕСА", width - margin - badgeWidth, y, 23f, gold, true, badgeWidth)
                row.lines.forEach { text ->
                    y += 43f
                    line(text, margin, y, setPaint.textSize, lavender)
                }
                y += 58f
            }
            if (visible.isEmpty()) line("Рабочие подходы не отмечены", margin, y, 33f, lavender)
            val hidden = exercises.size - visible.size
            val footer = if (hidden > 0) "Ещё $hidden упр. · полный отчёт в PDF" else "Полный отчёт в PDF"
            line(footer, margin, height - 31f, 26f, lavender)
            return ByteArrayOutputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun wrapSets(labels: List<String>, paint: TextPaint): List<String> {
        val lines = mutableListOf<String>()
        var current = ""
        for (label in labels) {
            val candidate = if (current.isEmpty()) label else "$current · $label"
            if (current.isNotEmpty() && paint.measureText(candidate) > contentWidth) {
                lines.add(current)
                current = label
                if (lines.size == 2) {
                    lines.add(TextUtils.ellipsize("$current · …", paint, contentWidth, TextUtils.TruncateAt.END).toString())
                    return lines
                }
            } else {
                current = candidate
            }
        }
        lines.add(current)
        return lines
    }

    private fun drawBackground(canvas: Canvas, height: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height,
            0xff49357b.toInt(),
            0xff1a152c.toInt(),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height, paint)
        paint.shader = null
        paint.color = 0x34342265
        val wave = Path().apply {
            moveTo(0f, height * .48f)
            cubicTo(width * .32f, height * .30f, width * .67f, height * .63f, width.toFloat(), height * .44f)
            lineTo(width.toFloat(), height)
            lineTo(0f, height)
            close()
        }
        canvas.drawPath(wave, paint)
        paint.color = 0x2c8a6be0
        canvas.drawRect(margin, 241f, width - margin, 243f, paint)
    }

    private data class ExerciseRow(val name: String, val lines: List<String>, val record: Boolean)
}
