package com.ipvio.stream

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SubtitleZipLimitTest {
    private fun zip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> for ((n, b) in entries) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
        return out.toByteArray()
    }

    @Test fun unpackingStopsAtTheTotalLimit() {
        val sub = ByteArray(1000) { 'a'.code.toByte() }
        val many = (1..9).map { "Show.S01E0$it.srt" to sub }
        // With 1000 bytes per file the total limit is 4000: the ninth file is never unpacked
        val picked = SubSearchLogic.fromZip(zip(many), season = 1, episode = 9, max = 1000)
        assertNotNull(picked)
        assertNotEquals("Show.S01E09.srt", picked!!.first)
    }

    @Test fun aNormalPackStillGivesTheAskedEpisode() {
        val many = (1..3).map { "Show.S01E0$it.srt" to "text".toByteArray() }
        assertEquals("Show.S01E02.srt", SubSearchLogic.fromZip(zip(many), season = 1, episode = 2)?.first)
    }
}
