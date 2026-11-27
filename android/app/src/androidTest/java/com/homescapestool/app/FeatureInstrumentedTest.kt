package com.homescapestool.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.homescapestool.app.device.GameFiles
import com.homescapestool.app.device.RootShell
import com.homescapestool.app.engine.Cards
import com.homescapestool.app.engine.CloneEngine
import com.homescapestool.app.engine.ContainerCodec
import com.homescapestool.app.engine.Cosmetics
import com.homescapestool.app.engine.CosmeticsData
import com.homescapestool.app.engine.SeasonTicket
import com.homescapestool.app.engine.SaveGame
import com.homescapestool.app.engine.applyOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Feature proof against the REAL save on this device. Read-only: every edit is
 * applied in memory and re-decoded; nothing is written to the game.
 */
@RunWith(AndroidJUnit4::class)
class FeatureInstrumentedTest {

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun liveSave(): SaveGame {
        assumeTrue("root not granted", RootShell.available(true))
        assumeTrue("Homescapes not installed", GameFiles.installed())
        val raw = GameFiles.pull()
        val codec = ContainerCodec.decode(raw)
        return SaveGame(codec.bytes)
    }

    @Test
    fun cardsPlanRunsOnTheLiveAlbum() {
        val save = liveSave()
        val album = Cards.read(save)
        assertTrue("live album should exist", album.present)
        val pick = (1..Cards.COUNT).first { it !in album.byNum }
        val plan = Cards.planGrants(save, listOf(pick), 1)
        assertTrue(plan.ops.isNotEmpty())
        assertTrue(save.applyOps(plan.ops).isEmpty())
        val out = SaveGame(save.commit())
        assertTrue(Cards.read(out).byNum.containsKey(pick))
    }

    @Test
    fun clonePlanTransplantsTheBundledDonor() {
        val target = liveSave()
        val donorBytes = ctx.assets.open("IGG-account.db").use { it.readBytes() }
        assertTrue("donor asset is present", donorBytes.size > 1_000_000)
        val donor = SaveGame(ContainerCodec.decode(donorBytes).bytes)

        val plan = CloneEngine.plan(donor, target, includeProgression = false)
        assertTrue("clone must carry content", plan.contentFields > 500)
        assertTrue("several roots must land", plan.perRoot.count { it.fields > 0 } >= 5)
        // The progression side stays untouched unless asked for.
        assertTrue(plan.ops.none { it.path == "Properties.level" })
        assertTrue(target.applyOps(plan.ops).isEmpty())
        val out = SaveGame(target.commit())
        assertNotNull(out)
        assertTrue(out.has("Repairs"))
    }

    @Test
    fun exoticFieldsDoNotCrashTheClonePlanner() {
        val target = liveSave()
        val donor = SaveGame(
            ContainerCodec.decode(ctx.assets.open("IGG-account.db").use { it.readBytes() }).bytes
        )
        val plan = CloneEngine.plan(donor, target, includeProgression = true)
        // Progression is clamped and reported.
        plan.progression.firstOrNull { it.path == "Properties.coins" }?.let {
            assertTrue(it.to < 2_000_000_000L)
        }
        assertTrue(plan.notes.isNotEmpty())
    }

    @Test
    fun cosmeticsGrantAndEquipOnTheLiveProfile() {
        val save = liveSave()
        val id = CosmeticsData.AVATARS.last().id
        val ops = ArrayList(Cosmetics.grant(save, Cosmetics.Kind.AVATARS, listOf(id)))
        ops.addAll(Cosmetics.equip(save, Cosmetics.Kind.AVATARS, id))
        assertTrue(save.applyOps(ops).isEmpty())
        val out = SaveGame(save.commit())
        assertEquals(id, out.string("Properties.avatarId"))
        assertTrue(Cosmetics.owned(out, Cosmetics.Kind.AVATARS).contains(id))
    }

    @Test
    fun seasonDiscoveryReadsTheLiveGameModifiers() {
        val save = liveSave()
        // The live save may or may not carry a GoldenTicket season; either way
        // discovery must not throw.
        val found = SeasonTicket.discover(save)
        assertTrue("discovery returned a list", found.size >= 0)
        found.firstOrNull()?.let { c ->
            assertTrue(c.source.endsWith("GoldenTicket"))
            assertTrue(!c.season.endsWith("RemoteGroup", ignoreCase = true))
        }
    }
}
