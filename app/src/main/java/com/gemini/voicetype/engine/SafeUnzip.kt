package com.gemini.voicetype.engine

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Hardened zip extraction for the downloaded offline model.
 *
 * Guards against:
 * - Zip Slip: entries such as `../../shared_prefs/x.xml` that escape [destDir].
 * - Zip bombs: caps on total unpacked bytes and entry count.
 * - Absolute paths and backslash tricks.
 *
 * Pure JVM (no Android types) so it is unit-tested in `SafeUnzipTest`.
 */
object SafeUnzip {

    /** The real model unpacks to ~68 MB in ~20 files. Generous caps, still bounded. */
    const val MAX_TOTAL_BYTES: Long = 200L * 1024 * 1024
    const val MAX_ENTRIES: Int = 2_000

    /**
     * Resolves [entryName] (with its first folder stripped) under [destDir].
     * Returns null for entries that should be skipped (root folder, macOS junk, hidden files).
     * Throws [IOException] for entries that try to leave [destDir].
     */
    fun resolveEntry(destDir: File, entryName: String): File? {
        val normalized = entryName.replace('\\', '/')
        val segments = normalized.split('/')
        if (normalized.startsWith("/") || segments.any { it == ".." }) {
            throw IOException("Blocked zip entry outside target folder")
        }
        if (normalized.startsWith("__MACOSX") || segments.any { it.startsWith(".") }) return null
        val relative = normalized.substringAfter('/', missingDelimiterValue = "")
        if (relative.isEmpty()) return null
        val out = File(destDir, relative)
        val destPath = destDir.canonicalPath + File.separator
        val outPath = out.canonicalPath
        if (!outPath.startsWith(destPath)) {
            throw IOException("Blocked zip entry outside target folder")
        }
        return out
    }

    /** Extracts [input] into [destDir], stripping the single top-level folder. */
    fun extractStrippingRoot(
        input: InputStream,
        destDir: File,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        maxEntries: Int = MAX_ENTRIES
    ) {
        var total = 0L
        var entries = 0
        val buffer = ByteArray(16 * 1024)
        ZipInputStream(input.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries++
                if (entries > maxEntries) throw IOException("Model archive has too many files")
                val outFile = resolveEntry(destDir, entry.name)
                if (outFile != null) {
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            while (true) {
                                val n = zis.read(buffer)
                                if (n < 0) break
                                total += n
                                if (total > maxTotalBytes) throw IOException("Model archive is too large")
                                fos.write(buffer, 0, n)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
