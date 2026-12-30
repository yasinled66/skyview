package com.arabaos.launcher.ui

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BatteryPdfTest {
    @Test fun createsOneReadablePageWithMissingMeasurements() {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "battery-test.pdf")
        try {
            val sheet = BatterySheet("Test", List(10) { "Ölçüm $it" to "—" })
            file.outputStream().use(sheet::write)
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                check(pdf.pageCount == 1)
                pdf.openPage(0).use { page -> check(page.width == 595 && page.height == 842) }
            }
        } finally { file.delete() }
    }
}
