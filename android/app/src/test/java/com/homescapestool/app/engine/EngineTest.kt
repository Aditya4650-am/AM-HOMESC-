package com.homescapestool.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Engine parity tests. These mirror the Windows engine's own cases so the
 * Android port can never silently drift from the desktop behaviour.
 */
class EngineTest {

    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8)

    @Test
    fun `plain json is read and edited byte surgically`() {
        val json = """{"Properties":{"coins":100,"LID_Lvl":34},"Repairs":{"a":1}}"""
        val codec = ContainerCodec.decode(bytes(json))
        assertEquals(false, codec.wasEncrypted)

        val save = SaveGame(codec.bytes)
        assertEquals(100L, save.number("Properties.coins"))
        save.set("Properties.coins", 5000L)
        val out = String(save.commit(), Charsets.UTF_8)
        assertEquals("""{"Properties":{"coins":5000,"LID_Lvl":34},"Repairs":{"a":1}}""", out)
    }

    @Test
    fun `an absent Properties level is created and LID_Lvl is preserved`() {
        val json = """{"Properties":{"coins":7,"LID_Lvl":34}}"""
        val save = SaveGame(bytes(json))
        assertTrue(!save.has("Properties.level"))
        save.setOrCreate("Properties.level", 34L)
        val out = String(save.commit(), Charsets.UTF_8)
        val back = SaveGame(bytes(out))
        assertEquals(34L, back.number("Properties.level"))
        assertEquals(34L, back.number("Properties.LID_Lvl"))
        assertEquals(7L, back.number("Properties.coins"))
    }

    @Test
    fun `two creates under one parent stay valid json`() {
        val save = SaveGame(bytes("""{"Properties":{"coins":7}}"""))
        save.create("Properties.level", 12L)
        save.create("Properties.spentStars", 3L)
        val out = String(save.commit(), Charsets.UTF_8)
        val back = SaveGame(bytes(out))
        assertEquals(12L, back.number("Properties.level"))
        assertEquals(3L, back.number("Properties.spentStars"))
        assertEquals(7L, back.number("Properties.coins"))
    }

    @Test
    fun `integrity mirrors re-derive from the staged numbers`() {
        val json = """{"Properties":{"coins":100,"earnedStars":40,"spentStars":5,""" +
            """"CeReas_R1":"R1: C=100,MTC=1000000,P=0,MP=5",""" +
            """"CeReas_R4":"R4: V:35,MV:22500"}}"""
        val save = SaveGame(bytes(json))
        save.set("Properties.coins", 777L)
        save.set("Properties.earnedStars", 50L)
        val applied = Integrity.refresh(save)
        assertTrue(applied.isNotEmpty())
        val back = SaveGame(save.commit())
        assertTrue(back.string(Integrity.R1).contains("C=777"))
        assertTrue(back.string(Integrity.R4).contains("V:45"))
        assertTrue(!back.string(Integrity.R4).contains("V:35"))
    }

    @Test
    fun `u32 star balance matches the client formula`() {
        val json = """{"Properties":{"earnedStars":-2147482755,"spentStars":1763}}"""
        val save = SaveGame(bytes(json))
        assertEquals(2147482778L, Integrity.expectedR4(save))
    }

    @Test
    fun `xor container round-trips through recovered key`() {
        // Build a realistic-size save, wrap it with a random 731-byte key, and
        // prove the statistical recovery finds the same key and round-trips.
        val sb = StringBuilder()
        sb.append("{\"Properties\":{\"coins\":7432,\"LID_Lvl\":34},\"Rows\":[")
        val filler = """{"name":"Item","step":2,"design":"new1","owned":true,"n":0},"""
        var i = 0
        while (sb.length < 240_000) {
            sb.append(filler.replace("\"n\":0", "\"n\":$i"))
            i++
        }
        sb.append("{}]}")
        val plain = bytes(sb.toString())

        val rnd = Random(42)
        val key = ByteArray(731) { (rnd.nextInt(95) + 32).toByte() }
        val wrapped = ByteArray(plain.size) { i ->
            (plain[i].toInt() xor key[i % key.size].toInt()).toByte()
        }

        val codec = ContainerCodec.decode(wrapped)
        assertTrue("container must be detected as XOR", codec.wasEncrypted)
        assertNotNull(codec.key)
        assertEquals(731, codec.key!!.size)

        val save = SaveGame(codec.bytes)
        assertEquals(7432L, save.number("Properties.coins"))
        save.set("Properties.coins", 999L)

        val reencoded = ContainerCodec.encode(save.commit(), codec)
        val again = ContainerCodec.decode(reencoded)
        assertEquals(999L, SaveGame(again.bytes).number("Properties.coins"))
    }

    @Test
    fun `wrong container is refused instead of guessed`() {
        val junk = ByteArray(2048) { (it * 37 + 11).toByte() }
        try {
            ContainerCodec.decode(junk)
        } catch (e: SaveError) {
            assertTrue(e.message!!.contains("neither plain JSON"))
            return
        }
        throw AssertionError("junk must be refused")
    }

    @Test
    fun `empty playrix value is readable and stays intact`() {
        val json = """{"Properties":{"coins":1,"Empty":,"Name":"x"}}"""
        val save = SaveGame(bytes(json))
        assertEquals(1L, save.number("Properties.coins"))
        assertEquals("x", save.string("Properties.Name"))
        save.set("Properties.coins", 2L)
        assertEquals("""{"Properties":{"coins":2,"Empty":,"Name":"x"}}""", String(save.commit(), Charsets.UTF_8))
    }
}
