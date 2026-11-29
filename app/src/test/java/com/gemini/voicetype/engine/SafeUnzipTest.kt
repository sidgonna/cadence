package com.gemini.voicetype.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SafeUnzipTest {
    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, data) ->
                z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test fun extractsAndStripsRootFolder() {
        val dir = Files.createTempDirectory("m").toFile()
        SafeUnzip.extractStrippingRoot(
            ByteArrayInputStream(zip("model-0.15/conf/model.conf" to "x".toByteArray(), "model-0.15/am/final.mdl" to "y".toByteArray())),
            dir
        )
        assertTrue(File(dir, "conf/model.conf").exists())
        assertTrue(File(dir, "am/final.mdl").exists())
    }

    @Test fun blocksZipSlip() {
        val parent = Files.createTempDirectory("p").toFile()
        val dir = File(parent, "model").apply { mkdirs() }
        try {
            SafeUnzip.extractStrippingRoot(ByteArrayInputStream(zip("root/../../evil.txt" to "pwn".toByteArray())), dir)
            fail("Zip Slip entry was not blocked")
        } catch (_: IOException) {
        }
        assertFalse(File(parent, "evil.txt").exists())
    }

    @Test fun blocksOversizeArchive() {
        val dir = Files.createTempDirectory("b").toFile()
        try {
            SafeUnzip.extractStrippingRoot(ByteArrayInputStream(zip("r/big.bin" to ByteArray(4096))), dir, maxTotalBytes = 1024)
            fail("Oversize archive was not blocked")
        } catch (_: IOException) {
        }
    }

    @Test fun skipsJunkEntries() {
        val dir = Files.createTempDirectory("j").toFile()
        assertNull(SafeUnzip.resolveEntry(dir, "__MACOSX/r/x"))
        assertNull(SafeUnzip.resolveEntry(dir, "r/.hidden"))
        assertNull(SafeUnzip.resolveEntry(dir, "r/"))
        assertEquals(File(dir, "a/b").canonicalPath, SafeUnzip.resolveEntry(dir, "r/a/b")!!.canonicalPath)
    }
}
