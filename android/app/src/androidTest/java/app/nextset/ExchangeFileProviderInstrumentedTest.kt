package app.nextset

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExchangeFileProviderInstrumentedTest {
    @Test
    fun shareContainsThreeFilesAndTypicalReportFitsOnePage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val startedAt = 1_798_500_000_000L
        val session = TrainingSession(
            id = UUID.randomUUID().toString(),
            planId = null,
            planName = "Силовая тренировка",
            status = SessionStatus.COMPLETED,
            startedAt = startedAt,
            endedAt = startedAt + 42 * 60_000L,
            exercises = listOf("Жим лёжа", "Тяга гантели", "Присед", "Жим гантелей", "Планка").mapIndexed { index, name ->
                SessionExercise(
                    id = "exercise-$index",
                    name = name,
                    position = index,
                    skipped = false,
                    tracksLoad = name != "Планка",
                    sets = List(3) { set ->
                        TrainingSet("set-$index-$set", set, "40", "10", SetKind.WORK, true, false, 0, null, 0)
                    },
                )
            },
        )
        val previous = session.copy(
            id = "previous",
            startedAt = startedAt - 86_400_000L,
            endedAt = startedAt - 83_880_000L,
            exercises = session.exercises.take(2).mapIndexed { index, exercise ->
                exercise.copy(sets = exercise.sets.map { if (index == 0) it.copy(weight = "37.5") else it })
            },
        )
        val later = session.copy(id = "later", endedAt = session.endedAt!! + 86_400_000L)
        val history = listOf(session, previous, later, session.copy(id = "other", ownerId = "other", endedAt = previous.endedAt))
        assertEquals(mapOf("Жим лёжа" to 40.0), workoutWeightRecords(session, history))
        val intent = createReportShareIntent(context, session, "Тестовый спортсмен", WeightUnit.KG, history)

        @Suppress("DEPRECATION")
        val uris = requireNotNull(intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
        val resolver = context.contentResolver
        try {
            assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
            assertEquals(listOf("image/jpeg", "application/pdf", "application/octet-stream"), uris.map(resolver::getType))
            val clip = requireNotNull(intent.clipData)
            assertEquals(uris, List(clip.itemCount) { clip.getItemAt(it).uri })

            val card = requireNotNull(resolver.openInputStream(uris[0]).use { BitmapFactory.decodeStream(it) })
            try {
                assertEquals(900, card.width)
            } finally {
                card.recycle()
            }
            PdfRenderer(requireNotNull(resolver.openFileDescriptor(uris[1], "r"))).use { renderer ->
                assertEquals(1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    val image = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    try {
                        page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        assertEquals(Color.WHITE, image.getPixel(0, page.height - 1))
                    } finally {
                        image.recycle()
                    }
                }
            }
            val archive = requireNotNull(resolver.openInputStream(uris[2])).use { it.readBytes() }
            assertEquals(session.id, decodeResultExport(archive).single().id)
        } finally {
            uris.forEach { resolver.delete(it, null, null) }
        }
    }

    @Test
    fun exposesPdfAndWorkoutArchiveWithReadableUrisAndMimeTypes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "exchange").apply { mkdirs() }
        val pdfBytes = "synthetic pdf".toByteArray()
        val archiveBytes = "synthetic archive".toByteArray()
        val pdf = File(directory, "test-${UUID.randomUUID()}.pdf")
        val archive = File(directory, "test-${UUID.randomUUID()}.rptworkouts")

        try {
            pdf.writeBytes(pdfBytes)
            archive.writeBytes(archiveBytes)

            val pdfUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdf)
            val archiveUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archive)

            assertEquals("content", pdfUri.scheme)
            assertEquals("content", archiveUri.scheme)
            assertEquals("application/pdf", context.contentResolver.getType(pdfUri))
            assertEquals("application/octet-stream", context.contentResolver.getType(archiveUri))
            assertArrayEquals(pdfBytes, requireNotNull(context.contentResolver.openInputStream(pdfUri)).use { it.readBytes() })
            assertArrayEquals(archiveBytes, requireNotNull(context.contentResolver.openInputStream(archiveUri)).use { it.readBytes() })
            assertTrue(pdf.exists() && archive.exists())
        } finally {
            pdf.delete()
            archive.delete()
        }
    }
}
