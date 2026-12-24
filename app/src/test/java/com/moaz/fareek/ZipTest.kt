package com.moaz.fareek

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class ZipTest {

    @Test fun zipsFilesWithRelativePaths() {
        val dir = createTempDir("fareek-zip")
        val a = File(dir, "main.py").apply { writeText("print(1)") }
        val sub = File(dir, "src").apply { mkdirs() }
        val b = File(sub, "util.py").apply { writeText("x = 2") }
        val out = File(dir.parentFile, "out-${System.nanoTime()}.zip")
        OutputFiles.zipInto(dir, listOf(a, b), out)

        assertTrue(out.exists())
        assertTrue(out.length() > 0)
        ZipFile(out).use { z ->
            val names = z.entries().toList().map { it.name }.sorted()
            assertEquals(listOf("main.py", "src/util.py"), names)
            val entry = z.getEntry("main.py")
            assertEquals("print(1)", z.getInputStream(entry).bufferedReader().readText())
        }
        out.delete()
    }

    @Test fun emptyListStillWritesValidZip() {
        val dir = createTempDir("fareek-zip-empty")
        val out = File(dir.parentFile, "empty-${System.nanoTime()}.zip")
        OutputFiles.zipInto(dir, emptyList(), out)
        assertTrue(out.exists())
        ZipFile(out).use { z -> assertEquals(0, z.entries().toList().size) }
        out.delete()
    }

    @Test fun humanSizes() {
        assertTrue(OutputFiles.human(512).contains("بايت"))
        assertTrue(OutputFiles.human(2048).contains("كيلو"))
        assertTrue(OutputFiles.human(5L * 1024 * 1024).contains("ميجا"))
    }
}
