package com.homescapestool.app.engine

/**
 * Season pass — discovery + the MAX_GP write.
 * Port of `src/engine/season-ticket.ts` and `MAX_GP.ts`.
 *
 * The season is never hard-coded: `GameModifiers` holds one entry per season
 * whose `source` ends in `GoldenTicket` and whose effects belong to this
 * player (`isLocalPlayer`). `RemoteGroup` entries are rejected — a source
 * shared with a remote group must never select it.
 *
 * MAX_GP writes both halves of a maxed season:
 *   Currency.<season>Points.amount      = 10000
 *   Currency.<season>Points.prevAmount  = 9999
 *   PlayerItems.<season>GoldenTicket    = 1
 */
object SeasonTicket {

    const val MAX_POINTS = 10_000L

    data class Candidate(
        val season: String,
        val source: String,
        val modifierPath: String,
        val inProgress: Boolean,
        val expirationTime: Long?,
    )

    data class Plan(
        val season: String,
        val source: String,
        val points: Long,
        val inProgress: Boolean,
        val ops: List<Op>,
    )

    private fun safeId(v: Any?): String? =
        (v as? String)?.takeIf { Regex("^[A-Za-z0-9_-]+$").matches(it) }

    fun discover(save: SaveGame): List<Candidate> {
        val out = ArrayList<Candidate>()
        if (!save.has("GameModifiers")) return out
        for (path in save.children("GameModifiers")) {
            val v = save.fieldValue(path) as? Map<*, *> ?: continue
            val groupId = safeId(v["groupId"]) ?: continue
            val source = safeId(v["source"]) ?: continue
            if (!source.endsWith("GoldenTicket")) continue
            if (Regex("RemoteGroup$", RegexOption.IGNORE_CASE).containsMatchIn(groupId)) continue

            val localEffects = v.values
                .mapNotNull { JsonParser.unwrap(it) as? Map<*, *> }
                .filter { it["isLocalPlayer"] == true }
            if (localEffects.isEmpty()) continue

            val expirations = localEffects.mapNotNull { (it["expirationTime"] as? Number)?.toLong() }
            val statePath = "SpecialEvents.$groupId.v.statesGraph.v.ptr.v.currentState"
            val inProgress = save.has(statePath) && save.string(statePath) == "InProgress"

            out.add(
                Candidate(
                    season = groupId,
                    source = source,
                    modifierPath = path,
                    inProgress = inProgress,
                    expirationTime = expirations.maxOrNull(),
                )
            )
        }
        return out
    }

    /** Choose the one live season, exactly like the desktop planner. */
    fun select(save: SaveGame, season: String? = null): Candidate {
        var choices = discover(save)
        if (season != null) {
            choices = choices.filter { it.season == season }
        } else if (choices.size > 1) {
            val live = choices.filter { it.inProgress }
            if (live.isNotEmpty()) choices = live
            if (choices.size > 1 && choices.all { it.expirationTime != null }) {
                val latest = choices.maxOf { it.expirationTime!! }
                choices = choices.filter { it.expirationTime == latest }
            }
        }
        if (choices.size != 1) {
            throw SaveError(
                if (choices.isEmpty()) "No local GoldenTicket found in GameModifiers"
                else "Ambiguous season: " + choices.joinToString { it.season }
            )
        }
        return choices[0]
    }

    /** Flat literal members under a parent, never a nested object. */
    private fun writeMembers(save: SaveGame, parent: String, members: Map<String, Long>, ops: MutableList<Op>) {
        if (!save.has(parent)) {
            ops.add(Op(parent, members, create = true))
            return
        }
        if (save.typeOf(parent) != "object") throw SaveError("$parent must be an object")
        val kids = save.children(parent)
        for ((key, value) in members) {
            val path = "$parent.$key"
            if (save.has(path) && path !in kids) {
                throw SaveError("$path is nested; expected a flat literal member of $parent")
            }
            if (save.has(path)) {
                if (save.typeOf(path) != "number") throw SaveError("$path must be a bare number")
                if (save.number(path) != value) ops.add(Op(path, value))
            } else {
                ops.add(Op(path, value, create = true))
            }
        }
    }

    fun planMax(save: SaveGame, points: Long = MAX_POINTS): Plan {
        val c = select(save)
        val ops = ArrayList<Op>()
        writeMembers(
            save, "Currency",
            mapOf(
                "${c.season}Points.amount" to points,
                "${c.season}Points.prevAmount" to (points - 1).coerceAtLeast(0),
            ),
            ops,
        )
        writeMembers(save, "PlayerItems", mapOf(c.source to 1L), ops)
        return Plan(c.season, c.source, points, c.inProgress, ops)
    }
}
