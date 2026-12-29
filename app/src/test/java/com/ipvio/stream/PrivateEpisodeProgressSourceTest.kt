package com.ipvio.stream

import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the source of a change that needs a device to run: Do not record "Seen" for titles in a private category. */
class PrivateEpisodeProgressSourceTest {
    private fun src(name: String) =
        java.io.File("src/main/java/com/ipvio/stream/$name").readText().split(Regex("\\s+")).joinToString(" ")

    @Test fun theFixStaysInPlace() {
        assertTrue("seen: Boolean) { if (PrivateCats.isPrivateId(seriesId)) return" in src("Store.kt"))
    }
}
