package com.cogan.fmmmania.core

/**
 * Player attributes whose location in the attribute record is proven
 * (5 saves compared against in-game screenshots, see docs/format-save.md).
 * [slots] are byte offsets from the start of the attribute bytes; when an
 * attribute has two slots the game shows their average.
 */
enum class Attribute(val label: String, val slots: List<Int>, val note: String = "") {
    PACE("Pace", listOf(10)),
    STRENGTH("Strength", listOf(11)),
    STAMINA("Stamina", listOf(12)),
    TECHNIQUE("Technique", listOf(13)),
    AGGRESSION("Aggression", listOf(15)),
    LEADERSHIP("Leadership", listOf(18), "Goalkeeper Communication follows this value"),
    AGILITY("Agility", listOf(29)),
    TEAMWORK("Teamwork", listOf(9, 25)),
}

/**
 * Attributes stored as a signed offset from a hidden per-player base (see docs/format-save.md,
 * probe saves of 19 Dec 2026). Within one player, +10 in every slot = +1 on screen. The base is
 * not decoded, so the app edits relative to the value the user reads in game, or pushes the
 * value to the top/bottom of the range.
 * [goalkeeperOnly]: the slot drives the shown value only for goalkeepers (outfield players
 * take Aerial from data that is not decoded yet).
 */
enum class RelativeAttribute(val label: String, val slots: List<Int>, val goalkeeperOnly: Boolean = false) {
    AERIAL("Aerial", listOf(30), goalkeeperOnly = true),
    CROSSING("Crossing", listOf(0)),
    DRIBBLING("Dribbling", listOf(1)),
    PASSING("Passing", listOf(7)),
    SHOOTING("Shooting", listOf(3, 4)),
    TACKLING("Tackling", listOf(2)),
    CREATIVITY("Creativity", listOf(22)),
    DECISIONS("Decisions", listOf(8)),
    MOVEMENT("Movement", listOf(23)),
    POSITIONING("Positioning", listOf(24)),
    HANDLING("Handling", listOf(27)),
    KICKING("Kicking", listOf(28)),
    REFLEXES("Reflexes", listOf(31)),
    THROWING("Throwing", listOf(33)),
}
