package com.homescapestool.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature-parity tests for the modules ported from cards.ts, season-ticket.ts,
 * cosmetics.ts and the clone route. Each case builds a realistic save shape,
 * applies the plan and re-reads the result — the same path the device flow takes.
 */
class FeatureEngineTest {

    private fun save(json: String) = SaveGame(json.toByteArray(Charsets.UTF_8))

    /* --------------------------------------------------------------- cards -- */

    @Test
    fun `cards bump an owned row and append a new one, re-deriving the set`() {
        val s = save(
            """{"SpecialEvents":{"CardsCollection":{"v":{"Core":{"v":{"OwnedCards":[{"t":"ds","v":{"cardId":"card_01","generatedCount":1,"inStockCount":1,"isNew":false}}],"OwnedSets":[{"t":"ds","v":{"setId":"set_01","lastSeenProgress":1,"isRewarded":false}}]}}}}}}"""
        )
        val plan = Cards.planGrants(s, listOf(1, 7), 1)
        assertEquals(1, plan.bumps.size)
        assertEquals(listOf(7), plan.added)
        assertTrue(plan.ops.any { it.append })

        val errs = s.applyOps(plan.ops)
        assertTrue(errs.toString(), errs.isEmpty())
        val out = SaveGame(s.commit())

        assertEquals(2L, out.number("${Cards.ALBUM}[0].v.inStockCount"))
        assertEquals(2L, out.arrayCount(Cards.ALBUM).toLong())
        assertEquals("card_07", out.string("${Cards.ALBUM}[1].v.cardId"))
        assertEquals(1L, out.number("${Cards.ALBUM}[1].v.inStockCount"))
        assertEquals(2L, out.number("${Cards.SETS}[0].v.lastSeenProgress"))
        assertEquals(2, Cards.read(out).uniqueOwned)
    }

    @Test
    fun `cards never exceed the event's stock cap`() {
        val s = save(
            """{"SpecialEvents":{"CardsCollection":{"v":{"Core":{"v":{"OwnedCards":[{"t":"ds","v":{"cardId":"card_03","generatedCount":4,"inStockCount":4}}],"OwnedSets":[]}}}}}}"""
        )
        val plan = Cards.planGrants(s, listOf(3), 3)
        assertTrue(plan.ops.isEmpty())
        assertEquals(listOf(3), plan.capped)
    }

    @Test
    fun `three new cards in one batch produce valid, complete json`() {
        val s = save("""{"SpecialEvents":{"CardsCollection":{"v":{"Core":{"v":{"OwnedCards":[],"OwnedSets":[]}}}}}}""")
        val plan = Cards.planGrants(s, listOf(10, 11, 12), 2)
        s.applyOps(plan.ops)
        val out = SaveGame(s.commit())
        assertEquals(3, out.arrayCount(Cards.ALBUM))
        assertEquals("card_12", out.string("${Cards.ALBUM}[2].v.cardId"))
        assertEquals(2L, out.number("${Cards.ALBUM}[2].v.inStockCount"))
    }

    /* -------------------------------------------------------------- season -- */

    private val seasonSave =
        """{"Currency":{"SSPProcedure46Points.amount":10,"SSPProcedure46Points.prevAmount":9},"PlayerItems":{"SSPProcedure46GoldenTicket":0},"GameModifiers":{"m1":{"t":"ds","v":{"groupId":"SSPProcedure46","source":"SSPProcedure46GoldenTicket","e1":{"t":"ds","v":{"isLocalPlayer":true,"expirationTime":1790000000}}}}}}"""

    @Test
    fun `season is discovered from GameModifiers and maxed in one plan`() {
        val s = save(seasonSave)
        assertEquals("SSPProcedure46", SeasonTicket.select(s).season)

        val plan = SeasonTicket.planMax(s)
        assertEquals(10_000L, plan.points)
        assertEquals(3, plan.ops.size)

        s.applyOps(plan.ops)
        val out = SaveGame(s.commit())
        assertEquals(10_000L, out.number("Currency.SSPProcedure46Points.amount"))
        assertEquals(9_999L, out.number("Currency.SSPProcedure46Points.prevAmount"))
        assertEquals(1L, out.number("PlayerItems.SSPProcedure46GoldenTicket"))

        assertEquals(0, SeasonTicket.planMax(out).ops.size)
    }

    @Test
    fun `a remote-group modifier is never selected`() {
        val s = save(
            """{"GameModifiers":{"m1":{"t":"ds","v":{"groupId":"SSPProcedure46RemoteGroup","source":"SSPProcedure46GoldenTicket","e1":{"t":"ds","v":{"isLocalPlayer":true,"expirationTime":1}}}}},"Currency":{}}"""
        )
        val e = runCatching { SeasonTicket.select(s) }.exceptionOrNull()
        assertNotNull(e)
        assertTrue(e!!.message!!.contains("No local GoldenTicket"))
    }

    /* ----------------------------------------------------------- cosmetics -- */

    @Test
    fun `avatars unlock flags and equip through Properties avatarId`() {
        val a = CosmeticsData.AVATARS[0].id
        val b = CosmeticsData.AVATARS[1].id
        val s = save("""{"Avatars":{"unlocked1":true},"Properties":{"coins":1}}""")
        s.applyOps(Cosmetics.grant(s, Cosmetics.Kind.AVATARS, listOf(a, b)))
        s.applyOps(Cosmetics.equip(s, Cosmetics.Kind.AVATARS, a))
        val out = SaveGame(s.commit())

        assertEquals("true", out.typeOf("Avatars.unlocked$a"))
        assertEquals("true", out.typeOf("Avatars.unlocked$b"))
        assertEquals(a, out.string("Properties.avatarId"))
        assertTrue(Cosmetics.owned(out, Cosmetics.Kind.AVATARS).containsAll(listOf(a, b)))
    }

    @Test
    fun `a frame on a fresh save materializes the tagged wrapper and ProfileData`() {
        val s = save("""{"Properties":{"coins":1}}""")
        val id = CosmeticsData.FRAMES.first().id
        val ops = ArrayList<Op>(Cosmetics.grant(s, Cosmetics.Kind.FRAMES, listOf(id)))
        ops.addAll(Cosmetics.equip(s, Cosmetics.Kind.FRAMES, id))
        s.applyOps(ops)
        val out = SaveGame(s.commit())

        val listPath = Cosmetics.Kind.FRAMES.listPath!!
        assertEquals(id, out.string(listPath))
        assertEquals(id, out.string("SpecialEvents.UserProfileFeature.v.ProfileData.v.FrameId"))
        assertEquals("ds", out.string("SpecialEvents.UserProfileFeature.v.FramesComponent.t"))
        JsonParser.parse(String(out.commit(), Charsets.UTF_8))
    }

    @Test
    fun `granting a style also mirrors NewItems`() {
        val s = save(
            """{"SpecialEvents":{"UserProfileFeature":{"v":{"AttributeComponent":{"v":{"ReceivedItems":"default","NewItems":"default"}}}}}}"""
        )
        val id = CosmeticsData.STYLES[2].id
        s.applyOps(Cosmetics.grant(s, Cosmetics.Kind.STYLES, listOf(id)))
        val out = SaveGame(s.commit())
        val list = out.string("SpecialEvents.UserProfileFeature.v.AttributeComponent.v.ReceivedItems")
        val mirrored = out.string("SpecialEvents.UserProfileFeature.v.AttributeComponent.v.NewItems")
        assertTrue(list.contains(id))
        assertTrue(mirrored.contains(id))
    }

    @Test
    fun `unknown cosmetic ids are refused, not written`() {
        val s = save("""{"Properties":{}}""")
        val e = runCatching { Cosmetics.grant(s, Cosmetics.Kind.FRAMES, listOf("no_such_frame")) }.exceptionOrNull()
        assertNotNull(e)
        assertTrue(e!!.message!!.contains("unknown"))
    }

    /* --------------------------------------------------------------- clone -- */

    private val donorJson =
        """{"Properties":{"level":655,"LID_Lvl":656,"coins":2144822766,"earnedStars":34,"spentStars":0},"Repairs":{"area1":{"v":{"@opened":true,"step":3}}},"RoomDesign":{"r1":"blue"},"Characters":{"c1":true},"Currency":{"Coins":1}}"""

    @Test
    fun `clone transplants content roots whole and keeps progress out`() {
        val donor = save(donorJson)
        val target = save("""{"Properties":{"level":40,"coins":100},"Repairs":null}""")

        val plan = CloneEngine.plan(donor, target, includeProgression = false)
        assertTrue(plan.progression.isEmpty())
        val paths = plan.ops.map { it.path }
        assertTrue(paths.contains("Repairs"))
        assertTrue(paths.contains("RoomDesign"))
        assertFalse(paths.contains("Properties.level"))

        target.applyOps(plan.ops)
        val out = SaveGame(target.commit())
        assertEquals("true", out.typeOf("Repairs.area1.v.@opened"))
        assertEquals(3L, out.number("Repairs.area1.v.step"))
        assertEquals("blue", out.string("RoomDesign.r1"))
        assertEquals(40L, out.number("Properties.level"))
        assertEquals(100L, out.number("Properties.coins"))
    }

    @Test
    fun `clone can opt into progression with the coin clamp and jump note`() {
        val donor = save(donorJson)
        val target = save("""{"Properties":{"level":40,"coins":100},"Repairs":null}""")

        val plan = CloneEngine.plan(donor, target, includeProgression = true)
        val coins = plan.progression.first { it.path == "Properties.coins" }
        assertEquals(2_000_000_000L - 1, coins.to)
        assertTrue(plan.notes.any { it.contains("clamped") })
        assertTrue(plan.notes.any { it.contains("jump") })

        target.applyOps(plan.ops)
        val out = SaveGame(target.commit())
        assertEquals(655L, out.number("Properties.level"))
        assertEquals(1_999_999_999L, out.number("Properties.coins"))
    }

    @Test
    fun `clone refuses a progression root outright`() {
        val donor = save(donorJson)
        val target = save("""{"Properties":{"level":40}}""")
        val e = runCatching {
            CloneEngine.plan(donor, target, roots = listOf("Properties", "Repairs"))
        }.exceptionOrNull()
        assertNotNull(e)
        assertTrue(e!!.message!!.contains("progression"))
    }

    @Test
    fun `clone splices into an existing object instead of replacing it`() {
        val donor = save("""{"Repairs":{"a":{"v":{"step":3}},"b":{"v":{"step":1}}}}""")
        val target = save("""{"Repairs":{"a":{"v":{"step":1}}}}""")
        val plan = CloneEngine.plan(donor, target)
        target.applyOps(plan.ops)
        val out = SaveGame(target.commit())
        assertEquals(3L, out.number("Repairs.a.v.step"))
        assertEquals(1L, out.number("Repairs.b.v.step"))
    }
}
