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

/** Attributes seen in game whose storage is not decoded yet (read-only list in the app). */
val PENDING_ATTRIBUTES = listOf(
    "Aerial", "Handling", "Kicking", "Reflexes", "Throwing", "Positioning",
    "Creativity", "Decisions", "Crossing", "Dribbling", "Passing", "Shooting",
    "Tackling", "Movement",
)
