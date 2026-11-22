package app.reptrack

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
