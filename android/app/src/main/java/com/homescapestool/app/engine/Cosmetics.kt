package com.homescapestool.app.engine

/**
 * Cosmetics — frames, name styles, badges, titles, avatars.
 * Port of `src/engine/cosmetics.ts`.
 *
 * Ownership lists are comma-separated strings inside the profile feature
 * (`…Component.v.ReceivedItems`); styles and ranks keep an identical copy in
 * `NewItems`, frames and badges leave it empty — that asymmetry was measured
 * on a save the game itself wrote. The equipped id lives in
 * `ProfileData.v`, which starts as `null` on fresh installs and is
 * materialized here with the canonical field set (permanent cosmetics carry
 * `ValidUntil = 0`; badge/rank carry an absolute expiry).
 */
object Cosmetics {

    enum class Kind(val label: String, val listPath: String?, val equipPath: String) {
        FRAMES("Avatar frames", "SpecialEvents.UserProfileFeature.v.FramesComponent.v.ReceivedItems", "SpecialEvents.UserProfileFeature.v.ProfileData.v.FrameId"),
        STYLES("Name styles", "SpecialEvents.UserProfileFeature.v.AttributeComponent.v.ReceivedItems", "SpecialEvents.UserProfileFeature.v.ProfileData.v.StyleId"),
        BADGES("Badges", "SpecialEvents.UserProfileFeature.v.BadgesComponent.v.ReceivedItems", "SpecialEvents.UserProfileFeature.v.ProfileData.v.BadgeId"),
        TITLES("Titles", "SpecialEvents.UserProfileFeature.v.RanksComponent.v.ReceivedItems", "SpecialEvents.UserProfileFeature.v.ProfileData.v.RankId"),
        AVATARS("Avatars", null, "Properties.avatarId");

        val mirrorNewItems: Boolean get() = this == STYLES || this == TITLES
        val items: List<CosmeticsData.Item>
            get() = when (this) {
                FRAMES -> CosmeticsData.FRAMES
                STYLES -> CosmeticsData.STYLES
                BADGES -> CosmeticsData.BADGES
                TITLES -> CosmeticsData.TITLES
                AVATARS -> CosmeticsData.AVATARS
            }
    }

    private const val PROFILE = "SpecialEvents.UserProfileFeature.v"
    private const val PROFILE_DATA_V = "$PROFILE.ProfileData.v"
    private const val FAR_FUTURE = 4_070_908_800L

    private fun profileFields(kind: Kind, id: String): Map<String, Any?> = when (kind) {
        Kind.FRAMES -> mapOf(
            "FrameId" to id,
            "FrameFallbackId" to "",
            "FrameValidUntil" to mapOf("t" to "i64", "v" to "0"),
        )
        Kind.STYLES -> mapOf(
            "StyleId" to id,
            "StyleFallbackId" to "",
            "StyleValidUntil" to mapOf("t" to "i64", "v" to "0"),
        )
        Kind.BADGES -> mapOf(
            "BadgeId" to id,
            "BadgeFallbackId" to "",
            "BadgeValidUntil" to mapOf("t" to "i64", "v" to FAR_FUTURE.toString()),
        )
        Kind.TITLES -> mapOf(
            "RankId" to id,
            "RankFallbackId" to "default",
            "RankValidUntil" to mapOf("t" to "i64", "v" to FAR_FUTURE.toString()),
        )
        Kind.AVATARS -> throw SaveError("avatars do not live in ProfileData")
    }

    fun assertIds(kind: Kind, ids: Collection<String>) {
        for (id in ids) {
            if (kind.items.none { it.id == id }) throw SaveError("unknown ${kind.name.lowercase()} id: \"$id\"")
        }
    }

    /** Ownership of `ids`, merged into whatever the save already has. */
    fun grant(save: SaveGame, kind: Kind, idsIn: Collection<String>): List<Op> {
        val ids = idsIn.toSet()
        assertIds(kind, ids)
        if (ids.isEmpty()) return emptyList()

        if (kind == Kind.AVATARS) {
            val missing = ids.filter { id ->
                val flag = "Avatars.unlocked$id"
                !save.has(flag) || save.typeOf(flag) != "true"
            }
            if (missing.isEmpty()) return emptyList()
            if (!save.has("Avatars")) {
                return listOf(Op("Avatars", missing.associate { "unlocked$it" to true }, create = true))
            }
            if (save.typeOf("Avatars") == "null") {
                return listOf(Op("Avatars", missing.associate { "unlocked$it" to true }))
            }
            return missing.map { Op("Avatars.unlocked$it", true) }
        }

        val listPath = kind.listPath!!
        val newPath = listPath.replace(Regex("\\.ReceivedItems$"), ".NewItems")
        val seedNew = if (kind.mirrorNewItems) ids.joinToString(",") else ""

        if (save.has(listPath)) {
            val current = save.string(listPath).split(",").filter { it.isNotEmpty() }
            val merged = ArrayList(current)
            for (id in ids) if (id !in merged) merged.add(id)
            if (merged.size == current.size) return emptyList()
            val ops = ArrayList<Op>()
            ops.add(Op(listPath, merged.joinToString(",")))
            if (kind.mirrorNewItems) {
                val curNew = if (save.has(newPath)) save.string(newPath).split(",").filter { it.isNotEmpty() } else emptyList()
                val mergedNew = ArrayList(curNew)
                for (id in merged) if (id !in mergedNew) mergedNew.add(id)
                if (mergedNew.size != curNew.size) {
                    ops.add(if (save.has(newPath)) Op(newPath, mergedNew.joinToString(",")) else Op(newPath, mergedNew.joinToString(","), create = true))
                }
            }
            return ops
        }

        val compV = listPath.substringBeforeLast('.')
        if (save.has(compV)) {
            if (save.typeOf(compV) == "null") {
                return listOf(Op(compV, mapOf("NewItems" to seedNew, "ReceivedItems" to ids.joinToString(","))))
            }
            return listOf(Op(listPath, ids.joinToString(","), create = true))
        }
        val wrapper = compV.substringBeforeLast('.')
        if (save.has(wrapper)) {
            return listOf(Op(compV, mapOf("NewItems" to seedNew, "ReceivedItems" to ids.joinToString(",")), create = true))
        }
        return listOf(
            Op(
                wrapper,
                mapOf("t" to "ds", "v" to mapOf("NewItems" to seedNew, "ReceivedItems" to ids.joinToString(","))),
                create = true,
            )
        )
    }

    /** Equip one id. Always grant first so the in-game picker accepts it. */
    fun equip(save: SaveGame, kind: Kind, id: String): List<Op> {
        assertIds(kind, listOf(id))
        if (kind == Kind.AVATARS) {
            return listOf(if (save.has(kind.equipPath)) Op(kind.equipPath, id) else Op(kind.equipPath, id, create = true))
        }
        if (!save.has(PROFILE_DATA_V)) {
            val wrapper = "$PROFILE.ProfileData"
            return if (save.has(wrapper)) {
                listOf(Op(PROFILE_DATA_V, profileFields(kind, id), create = true))
            } else {
                listOf(Op(wrapper, mapOf("t" to "ds", "v" to profileFields(kind, id)), create = true))
            }
        }
        if (save.typeOf(PROFILE_DATA_V) == "null") {
            return listOf(Op(PROFILE_DATA_V, profileFields(kind, id)))
        }
        return listOf(if (save.has(kind.equipPath)) Op(kind.equipPath, id) else Op(kind.equipPath, id, create = true))
    }

    /** Current owned ids for a kind (for the UI's "owned" marks). */
    fun owned(save: SaveGame, kind: Kind): Set<String> {
        if (kind == Kind.AVATARS) {
            return kind.items.mapNotNull { it.id }
                .filter { save.has("Avatars.unlocked$it") && save.typeOf("Avatars.unlocked$it") == "true" }
                .toSet()
        }
        val listPath = kind.listPath!!
        if (!save.has(listPath)) return emptySet()
        return save.string(listPath).split(",").filter { it.isNotEmpty() }.toSet()
    }
}
