package com.ipvio.stream

import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the source of a change that needs a device to run: Synchronize the one-time init of hidden categories, favourite categories and profiles. */
class StoreInitSynchronizedSourceTest {
    private fun src(name: String) =
        java.io.File("src/main/java/com/ipvio/stream/$name").readText().split(Regex("\\s+")).joinToString(" ")

    @Test fun theFixStaysInPlace() {
        assertTrue("@Synchronized" in src("HiddenCats.kt"))
        assertTrue("@Synchronized fun init(c: Context)" in src("CatFavs.kt"))
        assertTrue("@Synchronized fun init(c: Context)" in src("Profiles.kt"))
    }
}
