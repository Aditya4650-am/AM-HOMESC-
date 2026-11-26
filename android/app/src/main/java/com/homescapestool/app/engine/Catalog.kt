package com.homescapestool.app.engine

/**
 * The field catalog — the Android mirror of `src/engine/catalog.ts`.
 *
 * Only paths the desktop engine has proven against real saves are listed here.
 * `Properties.level` is the field the in-game Profile draws (a fresh save has
 * no such key at all and the profile falls back to Level 1); it is created on
 * write. `Properties.LID_Lvl` is a different, match-3-side field.
 */
data class Field(
    val path: String,
    val label: String,
    val group: String,
    val control: Control = Control.INT,
    val min: Long? = null,
    val max: Long? = null,
    val hint: String = "",
    val warning: String = "",
) {
    enum class Control { INT, TEXT }
}

data class FieldGroup(val id: String, val label: String, val fields: List<Field>)

object Catalog {

    private const val I32_MAX = 2_147_483_647L
    private const val I32_MIN = -2_147_483_648L

    val groups: List<FieldGroup> = listOf(
        FieldGroup(
            "core", "Account",
            listOf(
                Field("Properties.coins", "Coins", "core", min = 0, max = I32_MAX,
                    hint = "Mirrored into CeReas_R1 as C=."),
                Field("Properties.level", "Level", "core", min = 1, max = 100000,
                    hint = "The level the in-game Profile draws. Created on write when missing.",
                    warning = "Playrix scores progress server-side; keep jumps modest."),
                Field("Properties.LID_Lvl", "Match-3 level", "core", min = 1, max = 100000,
                    hint = "The match-3 level id in the local save — not the profile level."),
                Field("Properties.earnedStars", "Stars earned", "core", min = I32_MIN, max = I32_MAX,
                    hint = "Lifetime stars. Mirrored into CeReas_R4 as V=."),
                Field("Properties.spentStars", "Stars spent", "core", min = 0, max = I32_MAX,
                    hint = "Stars already spent on rooms."),
                Field("Properties.lives.current", "Lives", "core", min = 0, max = 9999),
            ),
        ),
        FieldGroup(
            "profile", "Profile",
            listOf(
                Field("Properties.name", "Player name", "profile", control = Field.Control.TEXT),
                Field("Properties.avatarId", "Avatar id", "profile", control = Field.Control.TEXT),
                Field("Properties.firstPlayTime", "Start date", "profile", min = 0, max = 4_102_444_800,
                    hint = "Unix seconds — the date on the profile card."),
            ),
        ),
        FieldGroup(
            "boosters", "Boosters",
            listOf(
                Field("PlayerItems.BombAndLineBoost", "Bomb & Line", "boosters", min = 0, max = 99999),
                Field("PlayerItems.LightningBoost", "Lightning", "boosters", min = 0, max = 99999),
                Field("PlayerItems.MultiplyFishBoost", "Fish x2", "boosters", min = 0, max = 99999),
                Field("PlayerItems.HammerBonus", "Hammer", "boosters", min = 0, max = 99999),
                Field("PlayerItems.HorizontalLineBoosterBonus", "Horizontal line", "boosters", min = 0, max = 99999),
                Field("PlayerItems.VerticalLineBoosterBonus", "Vertical line", "boosters", min = 0, max = 99999),
                Field("PlayerItems.ReshuffleBoosterBonus", "Reshuffle", "boosters", min = 0, max = 99999),
                Field("PlayerItems.SwapBoosterBonus", "Swap", "boosters", min = 0, max = 99999),
            ),
        ),
    )

    val all: List<Field> = groups.flatMap { it.fields }

    fun byPath(path: String): Field? = all.firstOrNull { it.path == path }
}
