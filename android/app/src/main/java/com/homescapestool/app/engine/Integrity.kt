package com.homescapestool.app.engine

/**
 * `Properties.CeReas_R*` integrity strings — port of `src/engine/integrity.ts`.
 *
 * What is PROVEN against real saves:
 *   - R1 `C=` equals `Properties.coins`.
 *   - R4 `V:` equals `(earnedStars mod 2^32) - spentStars`.
 *
 * These are exactly the two the game re-derives client-side and reports as a
 * `SecretValueValidationFailedEvent` when they disagree. R8/R9 booster mirrors
 * are stale snapshots (measured 2-off from live counts), so they are never
 * rewritten — only reported.
 */
object Integrity {

    const val R1 = "Properties.CeReas_R1"
    const val R4 = "Properties.CeReas_R4"
    const val R8 = "Properties.CeReas_R8"
    const val R9 = "Properties.CeReas_R9"

    private const val U32 = 4_294_967_296L

    fun toU32(n: Long): Long = ((n % U32) + U32) % U32

    fun expectedR4(save: SaveGame): Long {
        val earned = if (save.has("Properties.earnedStars")) save.number("Properties.earnedStars") else 0L
        val spent = if (save.has("Properties.spentStars")) save.number("Properties.spentStars") else 0L
        return toU32(earned) - spent
    }

    fun expectedR1(save: SaveGame): Long =
        if (save.has("Properties.coins")) save.number("Properties.coins") else 0L

    class Report(
        val r1Present: Boolean,
        val r1Raw: String,
        val r4Present: Boolean,
        val r4Raw: String,
        val expectedR1: Long,
        val expectedR4: Long,
    ) {
        val r1InSync: Boolean
            get() = !r1Present || r1Raw.contains("C=${expectedR1}")
        val r4InSync: Boolean
            get() = !r4Present || r4Raw.contains("V:${expectedR4}")
    }

    fun read(save: SaveGame): Report = Report(
        r1Present = save.has(R1),
        r1Raw = if (save.has(R1)) save.string(R1) else "",
        r4Present = save.has(R4),
        r4Raw = if (save.has(R4)) save.string(R4) else "",
        expectedR1 = expectedR1(save),
        expectedR4 = expectedR4(save),
    )

    /**
     * Re-derive R1 `C=` and R4 `V:` from the staged state. Call AFTER the
     * operator's edits are staged, so it reads the new numbers.
     */
    fun refresh(save: SaveGame): List<String> {
        val applied = ArrayList<String>()

        if (save.has(R1)) {
            val before = save.string(R1)
            val coins = expectedR1(save)
            val re = Regex("\\bC=\\d+")
            if (re.containsMatchIn(before)) {
                val after = re.replace(before) { "C=$coins" }
                if (after != before) {
                    save.set(R1, after)
                    applied.add("R1: C=$coins")
                }
            }
        }

        if (save.has(R4)) {
            val before = save.string(R4)
            val v = expectedR4(save)
            val re = Regex("\\bV:\\d+")
            if (re.containsMatchIn(before)) {
                val after = re.replace(before) { "V:$v" }
                if (after != before) {
                    save.set(R4, after)
                    applied.add("R4: V=$v")
                }
            }
        }
        return applied
    }
}
