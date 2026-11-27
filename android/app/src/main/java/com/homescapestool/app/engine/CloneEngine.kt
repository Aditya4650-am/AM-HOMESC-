package com.homescapestool.app.engine

/**
 * IGG account clone — port of the desktop clone (`src/server/main.ts` clone
 * route + `cloneProgress.ts`).
 *
 * A clone carries the donor's **content** (the visible home): rooms, designs,
 * garden, characters, avatars, costumes, photo albums. Progression roots are
 * never transplanted wholesale; the opt-in tick copies exactly five named
 * leaves (level, match-3 level, coins, earned/spent stars), clamped, with the
 * R1/R4 mirrors re-derived afterwards by the caller.
 *
 * Whole subtrees are spliced at the shallowest point the target cannot follow,
 * never leaf-by-leaf: a leaf merge through a null leaf writes literal
 * `"v.multyWindowData[0]…"` keys (measured: 3871 of them on the desktop).
 */
object CloneEngine {

    /** What a clone may carry: the things a player looks at. */
    val CONTENT_ROOTS: List<String> = listOf(
        "Repairs",
        "RepairsHistory",
        "StepsState",
        "QuestTargets",
        "Quests",
        "RoomDesign",
        "GardenObject",
        "RemovedObjects",
        "StorageErasers",
        "Characters",
        "Avatars",
        "Garment",
        "ClusterVsoEffects",
        "GameModifiers",
        "Minigame",
        "Match3",
        "SeasonPassInfoCache",
        "PhotoAlbums",
    )

    /** Roots the server scores against the account's own history. */
    val PROGRESS_ROOTS: Set<String> = setOf(
        "Properties", "AccumulatedSatistics", "PlayerHistory", "PlayerStatistic",
        "Incomes", "DailyBonus", "PlayerAchievements", "Currency", "Buyings",
        "Purchases", "SpecialEvents", "ExpeditionModule", "ASN_SAVE_DATA",
        "DevicesInfo", "NewGameEventsAutoStores", "GameTrophy", "Clan", "PAI",
        "UsedIds", "Tutorials", "AnalyticsProperties", "ABTests", "AdvertisingIdHist",
        "ExtendedMetricHistory", "LastCrashInfo", "Mechanics", "ReinstallsInfo",
        "PlayerItems",
    )

    const val COIN_CEILING = 2_000_000_000L
    const val LEVEL_JUMP_WARN = 200L

    data class RootReport(val root: String, var fields: Int, val mode: String, val skipped: Int)
    data class Progression(val path: String, val from: Long?, val to: Long)

    data class Plan(
        val ops: List<Op>,
        val perRoot: List<RootReport>,
        val progression: List<Progression>,
        val notes: List<String>,
        val contentFields: Int,
    )

    fun assertContentRoots(roots: List<String>) {
        for (r in roots) {
            val top = r.substringBefore('.')
            if (top in PROGRESS_ROOTS) {
                throw SaveError(
                    "refusing to clone \"$r\": $top is progression the server scores " +
                        "(AntiCheat.Server.ScoreValidation). A clone only carries what the " +
                        "account shows, never how far it has got."
                )
            }
        }
    }

    /** A donor value as a REAL JSON value, rebuilt from its span. */
    private fun dValue(donor: SaveGame, path: String): Any? {
        val m = donor.member(path)
        return when (m.type) {
            "object" -> {
                val out = LinkedHashMap<String, Any?>()
                for (ch in donor.children(path)) {
                    out[ch.removePrefix("$path.")] = dValue(donor, ch)
                }
                out
            }
            "array" -> donor.children(path).map { dValue(donor, it) }
            "string" -> donor.string(path)
            "number" -> donor.number(path)
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    private fun kindOf(v: Any?): String = when (v) {
        null -> "null"
        is List<*> -> "array"
        is Map<*, *> -> "object"
        is Boolean -> "boolean"
        is Number -> "number"
        else -> "string"
    }

    private fun kindOfType(type: String): String = when (type) {
        "true", "false" -> "boolean"
        else -> type
    }

    fun plan(
        donor: SaveGame,
        target: SaveGame,
        roots: List<String> = CONTENT_ROOTS,
        includeProgression: Boolean = false,
    ): Plan {
        assertContentRoots(roots)
        val ops = ArrayList<Op>()
        val perRoot = ArrayList<RootReport>()

        for (root in roots) {
            if (!donor.has(root)) {
                perRoot.add(RootReport(root, 0, "absent-in-donor", 0))
                continue
            }
            val leaves = donor.paths().filter { it.startsWith("$root.") }
            val dRootType = donor.typeOf(root)
            val tRootType = if (target.has(root)) target.typeOf(root) else null

            if (tRootType == null || tRootType == "null") {
                ops.add(
                    if (tRootType == null) Op(root, dValue(donor, root), create = true)
                    else Op(root, dValue(donor, root))
                )
                perRoot.add(RootReport(root, leaves.size, "whole-root", 0))
                continue
            }
            if (tRootType != "object" || dRootType != "object") {
                perRoot.add(RootReport(root, 0, "kept-target", leaves.size))
                continue
            }

            val covered = HashSet<String>()
            var fields = 0
            var skipped = 0
            var spliced = 0

            for (p in leaves) {
                // Walk the donor's own parent links so literal dotted keys stay literal.
                val chain = ArrayList<String>()
                var up: String? = p
                while (!up.isNullOrEmpty() && up != root) {
                    chain.add(0, up)
                    up = donor.index.members[up]?.parent
                }
                if (chain.any { it in covered }) continue

                var prefix = root
                for (i in chain.indices) {
                    val c = chain[i]
                    val tm = if (target.has(c)) target.member(c) else null
                    val last = i == chain.lastIndex

                    if (!last && tm != null && tm.type == "object") {
                        prefix = c
                        continue
                    }
                    if (tm != null && (tm.type == "object" || tm.type == "array")) {
                        skipped++; break
                    }
                    val name = c.substring(prefix.length + 1)
                    if (tm == null && (name.contains("[") || name.contains("]"))) {
                        skipped++; break
                    }
                    val dv = try { dValue(donor, c) } catch (_: Exception) { skipped++; break }
                    if (tm != null && tm.type != "null" && kindOfType(tm.type) != kindOf(dv)) {
                        skipped++; break
                    }
                    ops.add(if (tm != null) Op(c, dv) else Op(c, dv, create = true))
                    covered.add(c)
                    fields++
                    spliced++
                    break
                }
            }
            perRoot.add(RootReport(root, fields, if (spliced > 0) "splice" else "leaves", skipped))
        }

        if (ops.isEmpty()) throw SaveError("no content fields found on the built-in account")

        // Shallow paths first so a parent splice lands before anything nested.
        val sorted = ops.sortedBy { it.path.count { ch -> ch == '.' } }

        val progression = ArrayList<Progression>()
        val notes = ArrayList<String>()
        val all = ArrayList<Op>(sorted)
        if (includeProgression) {
            for (p in arrayOf(
                "Properties.level",
                "Properties.LID_Lvl",
                "Properties.coins",
                "Properties.earnedStars",
                "Properties.spentStars",
            )) {
                if (!donor.has(p)) continue
                var to = donor.number(p)
                if (p == "Properties.coins" && to >= COIN_CEILING) {
                    notes.add("donor coins ${fmt(to)} clamped to ${fmt(COIN_CEILING - 1)} (32-bit edge)")
                    to = COIN_CEILING - 1
                }
                val from = if (target.has(p)) runCatching { target.number(p) }.getOrNull() else null
                if ((p == "Properties.level" || p == "Properties.LID_Lvl") && to > (from ?: 1L) + LEVEL_JUMP_WARN) {
                    notes.add(
                        "level ${from ?: 1} → $to is a jump of ${to - (from ?: 1)}; Playrix scores " +
                            "progress against this account's own history, so a jump this size can " +
                            "raise the suspicious-activity window"
                    )
                }
                if (from == to) continue
                all.add(Op(p, to))
                progression.add(Progression(p, from, to))
            }
        }

        return Plan(all, perRoot, progression, notes, sorted.size)
    }

    private fun fmt(n: Long): String = "%,d".format(n)
}
