package app.nextset

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Printable workout summary styled with Next Set's Purple Pro palette. */
internal object WorkoutReportPdf {
    private const val pageWidth = 595
    private const val pageHeight = 842
    private const val margin = 38f
    private const val pageBottom = 786f
    private const val tableHeaderHeight = 21f
    private const val tableRowMinHeight = 19f

    private val inkColor = 0xff211c31.toInt()
    private val mutedColor = 0xff686276.toInt()
    private val accentColor = 0xff6843d6.toInt()
    private val accentLightColor = 0xffb4a0ff.toInt()
    private val brandColor = 0xff12101c.toInt()
    private val headerAccentColor = 0xff8957f6.toInt()
    private val surfaceColor = 0xfff4f2f8.toInt()
    private val borderColor = 0xffe5e1ee.toInt()

    fun create(session: TrainingSession, profileName: String, unit: WeightUnit): ByteArray {
        require(session.status == SessionStatus.COMPLETED && session.endedAt != null) {
            "Отчёт можно создать только для завершённой тренировки"
        }
        val endedAt = session.endedAt ?: error("Дата завершения тренировки не сохранена")
        val document = PdfDocument()
        val output = ByteArrayOutputStream()
        val dateFormat = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("ru"))
        val muted = paint(9f, color = mutedColor)
        val smallLabel = paint(8f, bold = true, color = mutedColor)
        val sectionTitle = paint(15f, bold = true, color = inkColor)
        val exerciseTitle = paint(11f, bold = true, color = inkColor)
        val tableText = paint(8.5f, color = inkColor)
        val tableHeaderText = paint(8f, bold = true, color = mutedColor)
        val tableWidths = floatArrayOf(29f, 126f, 91f, 79f, pageWidth - margin * 2 - 325f)
        var pageNumber = 0
        var y = 0f
        lateinit var page: PdfDocument.Page

        fun drawHeader(canvas: Canvas, continuation: Boolean) {
            val headerHeight = if (continuation) 55f else 70f
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), headerHeight, fill(brandColor))
            canvas.drawRect(0f, headerHeight - 4f, pageWidth.toFloat(), headerHeight, fill(headerAccentColor))
            if (continuation) {
                canvas.drawText("Next Set", margin, 23f, paint(13f, bold = true, color = -1))
                canvas.drawText("Отчёт тренировки · продолжение", margin, 40f, paint(9f, color = accentLightColor))
                canvas.drawText(
                    pageNumber.toString(),
                    pageWidth - margin,
                    23f,
                    paint(9f, bold = true, color = -1).apply {
                        textAlign = Paint.Align.RIGHT
                    },
                )
            } else {
                canvas.drawText("Next Set", margin, 28f, paint(16f, bold = true, color = -1))
                canvas.drawText("Отчёт тренировки", margin, 51f, paint(16f, bold = true, color = accentLightColor))
            }
        }

        fun startPage() {
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            page.canvas.drawColor(Color.WHITE)
            drawHeader(page.canvas, continuation = pageNumber > 1)
            y = if (pageNumber == 1) 83f else 67f
        }

        fun finishPage() {
            val footerPaint = paint(8f, color = mutedColor)
            page.canvas.drawLine(
                margin,
                804f,
                pageWidth - margin,
                804f,
                fill(borderColor).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                },
            )
            page.canvas.drawText(
                "Next Set · ${session.planName.ellipsized(footerPaint, pageWidth - margin * 2 - 60f)}",
                margin,
                823f,
                footerPaint,
            )
            page.canvas.drawText("$pageNumber", pageWidth - margin, 823f, footerPaint.apply { textAlign = Paint.Align.RIGHT })
            document.finishPage(page)
        }

        fun nextPage() {
            finishPage()
            startPage()
        }

        fun ensureSpace(height: Float) {
            if (y + height > pageBottom) nextPage()
        }

        fun drawParagraph(value: String, textPaint: Paint, extraGap: Float = 0f, maxWidth: Float = pageWidth - margin * 2) {
            val lineHeight = textPaint.textSize + 4f
            wrapText(value, textPaint, maxWidth).forEach { line ->
                if (y + lineHeight > pageBottom) nextPage()
                page.canvas.drawText(line, margin, y + textPaint.textSize, textPaint)
                y += lineHeight
            }
            y += extraGap
        }

        fun weightLabel(kilograms: Double): String {
            val displayed = fromKilograms(kilograms, unit)
            val number = if (displayed % 1.0 == 0.0) {
                displayed.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", displayed).trimEnd('0').trimEnd('.')
            }
            return "$number ${if (unit == WeightUnit.KG) "кг" else "lb"}"
        }

        fun drawStatCards() {
            val gap = 9f
            val cardHeight = 42f
            ensureSpace(cardHeight + 8f)
            val duration = (endedAt - session.startedAt).coerceAtLeast(0) / 60_000L
            val stats = buildList {
                add("ДЛИТЕЛЬНОСТЬ" to "$duration мин")
                add("УПРАЖНЕНИЯ" to session.exercises.size.toString())
                add("РАБОЧИЕ ПОДХОДЫ" to session.completedSets.toString())
                session.maxWeightKg?.let { add("ЛУЧШИЙ РАБОЧИЙ ВЕС" to weightLabel(it)) }
            }
            val cardWidth = (pageWidth - margin * 2 - gap * (stats.size - 1)) / stats.size
            stats.forEachIndexed { index, (label, value) ->
                val left = margin + index * (cardWidth + gap)
                val rect = RectF(left, y, left + cardWidth, y + cardHeight)
                page.canvas.drawRoundRect(rect, 10f, 10f, fill(surfaceColor))
                page.canvas.drawText(label, left + 10f, y + 14f, smallLabel)
                val valuePaint = paint(16f, bold = true, color = inkColor)
                page.canvas.drawText(value.ellipsized(valuePaint, cardWidth - 20f), left + 10f, y + 33f, valuePaint)
            }
            y += cardHeight + 8f
        }

        fun drawSessionDetails() {
            val availableWidth = pageWidth - margin * 2
            val namePaint = paint(11f, bold = true, color = inkColor)
            val nameLines = wrapText(profileName.ifBlank { "Next Set" }, namePaint, availableWidth - 24f)
            val cardHeight = 50f + (nameLines.size - 1).coerceAtLeast(0) * 14f
            ensureSpace(cardHeight + 12f)
            page.canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + cardHeight), 10f, 10f, fill(surfaceColor))
            page.canvas.drawText("СПОРТСМЕН", margin + 12f, y + 12f, smallLabel)
            nameLines.forEachIndexed { index, line ->
                page.canvas.drawText(line, margin + 12f, y + 25f + index * 13f, namePaint)
            }
            val dateY = y + 35f + (nameLines.size - 1).coerceAtLeast(0) * 13f
            val halfWidth = (availableWidth - 24f) / 2f
            val detailLabel = paint(7.5f, color = mutedColor)
            val datePaint = paint(8.5f, color = inkColor)
            page.canvas.drawText("НАЧАЛО", margin + 12f, dateY, detailLabel)
            page.canvas.drawText("ЗАВЕРШЕНИЕ", margin + 12f + halfWidth, dateY, detailLabel)
            val dateValueY = dateY + 10f
            page.canvas.drawText(
                dateFormat.format(Date(session.startedAt)).ellipsized(datePaint, halfWidth - 8f),
                margin + 12f,
                dateValueY,
                datePaint,
            )
            page.canvas.drawText(
                dateFormat.format(Date(endedAt)).ellipsized(datePaint, halfWidth - 8f),
                margin + 12f + halfWidth,
                dateValueY,
                datePaint,
            )
            y += cardHeight + 8f
        }

        fun drawTableHeader() {
            val height = tableHeaderHeight
            page.canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + height), 6f, 6f, fill(surfaceColor))
            val headers = listOf("№", "ТИП", "ВЕС", "ПОВТОРЫ", "СТАТУС")
            var left = margin
            headers.forEachIndexed { index, label ->
                page.canvas.drawText(label, left + 7f, y + 14f, tableHeaderText)
                left += tableWidths[index]
            }
            y += height
        }

        fun cellLines(value: String, width: Float): List<String> {
            val lines = wrapText(value.ifBlank { "—" }, tableText, width - 12f)
            if (lines.size <= 3) return lines
            return lines.take(3).toMutableList().also { it[2] = (it[2] + "…").ellipsized(tableText, width - 12f) }
        }

        try {
            startPage()
            drawParagraph(session.planName, sectionTitle, extraGap = 3f)
            drawSessionDetails()
            drawStatCards()

            if (session.comment.isNotBlank()) {
                ensureSpace(22f)
                page.canvas.drawText("КОММЕНТАРИЙ", margin, y + 8f, smallLabel)
                y += 12f
                drawParagraph(session.comment, paint(9.5f, color = mutedColor), extraGap = 11f)
            }

            val firstExerciseReserve = session.exercises.firstOrNull()?.let { exercise ->
                val titleLines = wrapText("1. ${exercise.name}", exerciseTitle, pageWidth - margin * 2 - 20f)
                8f + titleLines.size * 13f + if (exercise.skipped) 26f else tableHeaderHeight + tableRowMinHeight + 5f
            } ?: 0f
            ensureSpace(21f + firstExerciseReserve)
            page.canvas.drawText("УПРАЖНЕНИЯ", margin, y + 15f, sectionTitle)
            y += 21f

            session.exercises.forEachIndexed { exerciseIndex, exercise ->
                val headingText = "${exerciseIndex + 1}. ${exercise.name}"
                val headingLines = wrapText(headingText, exerciseTitle, pageWidth - margin * 2 - 20f)
                val headingHeight = 8f + headingLines.size * 13f
                val minimumBlock = headingHeight + if (exercise.skipped) 26f else tableHeaderHeight + tableRowMinHeight + 5f
                ensureSpace(minimumBlock)

                page.canvas.drawRoundRect(
                    RectF(margin, y, pageWidth - margin, y + headingHeight),
                    7f,
                    7f,
                    fill(surfaceColor),
                )
                headingLines.forEachIndexed { lineIndex, line ->
                    page.canvas.drawText(line, margin + 10f, y + 14f + lineIndex * 13f, exerciseTitle)
                }
                y += headingHeight + 3f

                if (exercise.skipped) {
                    val skippedHeight = 19f
                    page.canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + skippedHeight), 6f, 6f, fill(0xfff4f2f8.toInt()))
                    page.canvas.drawText("Упражнение пропущено", margin + 9f, y + 13f, muted)
                    y += skippedHeight + 7f
                } else if (exercise.sets.isEmpty()) {
                    page.canvas.drawText("Нет сохранённых подходов", margin + 2f, y + 14f, muted)
                    y += 26f
                } else {
                    drawTableHeader()
                    exercise.sets.forEachIndexed { setIndex, set ->
                        val kind = if (set.kind == SetKind.WARMUP) "Разминка" else "Рабочий"
                        val weight = parseFiniteWeight(set.weight)?.let(::weightLabel).orEmpty().ifBlank { "—" }
                        val reps = set.reps.ifBlank { "—" }
                        val status = when {
                            set.skipped -> "Пропуск"
                            set.done -> "Выполнен"
                            else -> "Не отмечен"
                        }
                        val values = listOf((setIndex + 1).toString(), kind, weight, reps, status)
                        val linesByCell = values.mapIndexed { index, value -> cellLines(value, tableWidths[index]) }
                        val lineCount = linesByCell.maxOf { it.size }
                        val rowHeight = maxOf(tableRowMinHeight, lineCount * 10.5f + 7f)
                        if (y + rowHeight > pageBottom) {
                            nextPage()
                            val continuationPaint = paint(9f, bold = true, color = accentColor)
                            page.canvas.drawText(
                                exercise.name.ellipsized(continuationPaint, pageWidth - margin * 2),
                                margin,
                                y + 11f,
                                continuationPaint,
                            )
                            y += 17f
                            drawTableHeader()
                        }

                        val rowColor = if (setIndex % 2 == 0) -1 else surfaceColor
                        page.canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, fill(rowColor))
                        page.canvas.drawLine(
                            margin,
                            y + rowHeight,
                            pageWidth - margin,
                            y + rowHeight,
                            fill(borderColor).apply {
                                style = Paint.Style.STROKE
                                strokeWidth = 0.6f
                            },
                        )
                        var left = margin
                        linesByCell.forEachIndexed { index, lines ->
                            val lineHeight = 10.5f
                            val firstBaseline = y + (rowHeight - lines.size * lineHeight) / 2f + tableText.textSize
                            lines.forEachIndexed { lineIndex, line ->
                                val cellPaint = if (index == 4) {
                                    when {
                                        set.skipped -> paint(8.2f, bold = true, color = mutedColor)
                                        set.done -> paint(8.2f, bold = true, color = accentColor)
                                        else -> paint(8.2f, color = mutedColor)
                                    }
                                } else {
                                    tableText
                                }
                                page.canvas.drawText(line, left + 7f, firstBaseline + lineIndex * lineHeight, cellPaint)
                            }
                            left += tableWidths[index]
                        }
                        y += rowHeight
                    }
                    y += 7f
                }
            }

            finishPage()
            document.writeTo(output)
            return output.toByteArray()
        } finally {
            document.close()
        }
    }

    private fun wrapText(value: String, textPaint: Paint, maxWidth: Float): List<String> {
        if (value.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        value.lines().forEach { source ->
            if (source.isBlank()) {
                lines += ""
                return@forEach
            }
            var line = ""
            source.trim().split(Regex("\\s+")).forEach { word ->
                if (textPaint.measureText(word) > maxWidth) {
                    if (line.isNotEmpty()) {
                        lines += line
                        line = ""
                    }
                    var fragment = ""
                    word.forEach { character ->
                        val candidate = fragment + character
                        if (fragment.isNotEmpty() && textPaint.measureText(candidate) > maxWidth) {
                            lines += fragment
                            fragment = character.toString()
                        } else {
                            fragment = candidate
                        }
                    }
                    line = fragment
                } else {
                    val candidate = if (line.isEmpty()) word else "$line $word"
                    if (line.isNotEmpty() && textPaint.measureText(candidate) > maxWidth) {
                        lines += line
                        line = word
                    } else {
                        line = candidate
                    }
                }
            }
            if (line.isNotEmpty()) lines += line
        }
        return lines.ifEmpty { listOf("") }
    }

    private fun String.ellipsized(textPaint: Paint, maxWidth: Float): String {
        if (textPaint.measureText(this) <= maxWidth) return this
        val suffix = "…"
        var end = length
        while (end > 0 && textPaint.measureText(substring(0, end) + suffix) > maxWidth) end--
        return substring(0, end) + suffix
    }

    private fun paint(size: Float, bold: Boolean = false, color: Int = inkColor) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
}
