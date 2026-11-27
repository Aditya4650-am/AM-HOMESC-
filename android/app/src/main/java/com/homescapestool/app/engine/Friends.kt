package com.homescapestool.app.engine

/**
 * Friends — read from the save's own friends storage.
 *
 * Desktop equivalent (CardsSection.tsx): discover
 * `SpecialEvents.UserProfileFeature.v.UserProfileFriendsStorage.v.Friends.v.`
 * and group the leaves by the save id in front of `.v.playerName` /
 * `.v.playerLevel`. Nothing is invented: a save with no friends yields an empty
 * list, and an entry without a name still shows its id.
 */
object Friends {

    private const val BASE = "SpecialEvents.UserProfileFeature.v.UserProfileFriendsStorage.v.Friends.v"

    data class Friend(val id: String, val name: String?, val level: Long?)

    fun read(save: SaveGame): List<Friend> {
        if (!save.has(BASE)) return emptyList()
        val out = LinkedHashMap<String, Friend>()
        for (child in save.children(BASE)) {
            val id = child.removePrefix("$BASE.")
            if (id.isEmpty()) continue
            val namePath = "$child.v.playerName"
            val levelPath = "$child.v.playerLevel"
            val name = if (save.has(namePath)) runCatching { save.string(namePath) }.getOrNull() else null
            val level = if (save.has(levelPath)) runCatching { save.number(levelPath) }.getOrNull() else null
            out[id] = Friend(id, name?.takeIf { it.isNotBlank() }, level)
        }
        return out.values.sortedBy { (it.name ?: it.id).lowercase() }
    }
}
