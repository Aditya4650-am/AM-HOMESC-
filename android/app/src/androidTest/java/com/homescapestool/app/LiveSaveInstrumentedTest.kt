package com.homescapestool.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.homescapestool.app.device.GameFiles
import com.homescapestool.app.device.RootShell
import com.homescapestool.app.engine.ContainerCodec
import com.homescapestool.app.engine.Integrity
import com.homescapestool.app.engine.SaveGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device proof against the REAL SaveGame.db of the installed game.
 *
 * Read-only: the file is pulled into memory, decoded, edited in memory and
 * re-decoded. Nothing is ever written to the device by this test.
 */
@RunWith(AndroidJUnit4::class)
class LiveSaveInstrumentedTest {

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun rootIsAvailable() {
        assumeTrue("root not granted on this device", RootShell.available(true))
        assertTrue(RootShell.text("id").contains("uid=0"))
    }

    @Test
    fun readsTheLiveSaveAndRoundTripsAnEdit() {
        assumeTrue("root not granted", RootShell.available(true))
        assumeTrue("Homescapes not installed", GameFiles.installed())

        val raw = GameFiles.pull()
        assertTrue("save too small", raw.size > 10_000)

        val codec = ContainerCodec.decode(raw)
        val save = SaveGame(codec.bytes)
        assertTrue("missing coins", save.has("Properties.coins"))
        assertTrue("missing LID_Lvl", save.has("Properties.LID_Lvl"))

        val beforeCoins = save.number("Properties.coins")
        val beforeLevel = if (save.has("Properties.level")) save.number("Properties.level") else null

        save.setOrCreate("Properties.level", 34L)
        save.set("Properties.coins", 123_456L)
        val mirrors = Integrity.refresh(save)

        val out = ContainerCodec.encode(save.commit(), codec)
        val check = ContainerCodec.decode(out)
        val verify = SaveGame(check.bytes)

        assertEquals(123_456L, verify.number("Properties.coins"))
        assertEquals(34L, verify.number("Properties.level"))
        assertTrue("live save must hold a real coin count", beforeCoins >= 0)
        // This account's save carries no CeReas_R1/R4 mirrors at all, and the
        // engine must never invent them; when they exist, refresh reports each.
        val hadMirrors = save.has(Integrity.R1) || save.has(Integrity.R4)
        assertEquals(hadMirrors, mirrors.isNotEmpty())
    }
}
