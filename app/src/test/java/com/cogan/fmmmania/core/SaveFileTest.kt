package com.cogan.fmmmania.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Tests run against the owner's real saves, which are never committed.
 * Set FMM_SAVES to a folder containing:
 *   A.dat  - original save (Transfer Budget 141,876,000)
 *   C.dat  - Transfer Budget changed to 17,742,000 (stored 17,741,576)
 *   S2.dat .. S5.dat - Dubravka edited through the In-Game Editor
 *   B1.dat - a second career (Bournemouth), different database size
 *   B2.dat - B1 after Adjust Budgets moved everything to wages
 *            (screenshot: Transfer Budget £0, Wage Budget £3.18M per week)
 *   P1.dat .. P4.dat - S5 with Dubravka's relative attribute bytes changed by FMM Mania
 *                      (probe saves; In-Game Editor screenshots of each, 19 Dec 2026)
 */
class SaveFileTest {

    private val dir = File(System.getProperty("fmm.saves") ?: "")

    private fun load(name: String): SaveFile {
        val f = File(dir, name)
        assumeTrue("save $name not available", f.isFile)
        return SaveFile(f.readBytes())
    }

    private fun dubravka(s: SaveFile) = s.players.single { it.name == "Martin Dubravka" }

    @Test
    fun readsTitleAndTables() {
        val s = load("C.dat")
        assertEquals("1/7/19 - Reza Cogan (Newcastle)", s.title)
        assertEquals("Newcastle", s.managedClub)
        assertEquals("Reza Cogan", s.managerName)
        assertEquals("1/7/19", s.gameDate)
        // later saves carry a '~' after the title
        assertEquals("Newcastle", load("S5.dat").managedClub)
        assertTrue(s.personCount > 10000)
        assertTrue(s.attrCount > 10000)
        val newcastle = s.players.filter { it.club == "Newcastle" }
        assertTrue("squad size ${newcastle.size}", newcastle.size >= 30)
        val d = dubravka(s)
        assertEquals(14, d.birthDayOfYear)
        assertEquals(1989, d.birthYear)
        assertEquals(9468, d.attrIndex)
    }

    /** Values read from the in-game profile screenshots sent by the owner. */
    @Test
    fun attributesMatchScreenshots() {
        val expected = mapOf(
            // Pace, Strength, Stamina, Technique, Aggression, Leadership, Agility, Teamwork
            "C.dat" to listOf(10, 12, 10, 10, 9, 13, 12, 11),
            "S2.dat" to listOf(10, 12, 10, 10, 9, 13, 12, 15),
            "S3.dat" to listOf(17, 20, 15, 10, 12, 15, 20, 15),
            "S4.dat" to listOf(19, 20, 18, 15, 16, 18, 17, 16),
            "S5.dat" to listOf(20, 12, 20, 10, 10, 14, 20, 14),
        )
        for ((file, values) in expected) {
            val s = load(file)
            val d = dubravka(s)
            val actual = Attribute.values().map { s.getAttribute(d, it) }
            assertEquals(file, values, actual)
        }
    }

    @Test
    fun transferBudgetMatchesScreens() {
        val a = load("A.dat")
        val fa = a.findTransferBudget(141_876_000)
        assertEquals(1, fa.size)
        assertEquals(141_876_000L, fa[0].value)

        val c = load("C.dat")
        val fc = c.findTransferBudget(17_742_000)
        assertEquals(1, fc.size)
        assertEquals(17_741_576L, fc[0].value)
        assertEquals(fa[0].offset - 3, fc[0].offset)
    }

    /** The managed club's budget is found from the title alone, at the offset proven by the screenshots. */
    @Test
    fun clubBudgetFoundAutomatically() {
        val a = load("A.dat")
        assertEquals("Newcastle United", a.club?.name)
        assertEquals(366, a.club?.index)
        assertEquals(688, a.club?.id)
        val fa = a.clubBudget!!
        assertEquals(a.findTransferBudget(141_876_000).single(), fa)

        for (name in listOf("C.dat", "S2.dat", "S3.dat", "S4.dat", "S5.dat")) {
            val c = load(name)
            val fc = c.clubBudget!!
            assertEquals(name, 17_741_576L, fc.value)
            assertEquals(name, fa.offset - 3, fc.offset)
        }

        // Second career: other club, other database size, table at another offset.
        val b = load("B1.dat")
        assertEquals("Bournemouth", b.managedClub)
        assertEquals("AFC Bournemouth", b.club?.name)
        assertEquals(281, b.club?.index)
        assertEquals(600, b.club?.id)
        // Club Finances screenshot from this career shows £105,484,000.
        assertEquals(105_483_608L, b.clubBudget!!.value)
    }

    @Test
    fun editClubBudgetChangesOnlyThatField() {
        for (name in listOf("A.dat", "B1.dat")) {
            val s = load(name)
            val original = s.bytes.copyOf()
            val f = s.clubBudget!!
            s.setMoney(f, SaveFile.MAX_MONEY)
            val reread = SaveFile(s.bytes.copyOf())
            assertEquals(name, f.offset, reread.clubBudget!!.offset)
            assertEquals(name, SaveFile.MAX_MONEY, reread.clubBudget!!.value)
            assertOnlyChanged(original, s.bytes, f.offset until f.offset + 8)
        }
    }

    /**
     * Weekly Wage Budget. Screenshots: B1 £1.15M, B2 £3.18M, S5-based uji_A £4.21M.
     * Adjust Budgets moves money 52:1, which ties A and C together.
     */
    @Test
    fun wageBudgetFoundAutomatically() {
        val expected = mapOf(
            "A.dat" to 1_827_987L, "C.dat" to 4_215_187L, "S2.dat" to 4_215_187L, "S3.dat" to 4_215_187L,
            "S4.dat" to 4_215_187L, "S5.dat" to 4_215_187L, "P1.dat" to 4_215_187L, "P2.dat" to 4_215_187L,
            "P3.dat" to 4_215_187L, "P4.dat" to 4_215_187L, "B1.dat" to 1_156_545L, "B2.dat" to 3_185_076L,
        )
        for ((name, wage) in expected) assertEquals(name, wage, load(name).wageBudget?.value)
        val a = load("A.dat")
        val c = load("C.dat")
        val movedA = a.clubBudget!!.value - c.clubBudget!!.value
        assertTrue(Math.abs(movedA - (4_215_187L - 1_827_987L) * 52) < 52)
        val b1 = load("B1.dat")
        val b2 = load("B2.dat")
        assertEquals(0L, b2.clubBudget!!.value)
        assertEquals(b1.club?.index, b2.club?.index)
        assertTrue(Math.abs(b1.clubBudget!!.value - (3_185_076L - 1_156_545L) * 52) < 52)
    }

    @Test
    fun editWageBudgetChangesOnlyThatField() {
        for (name in listOf("A.dat", "B2.dat")) {
            val s = load(name)
            val original = s.bytes.copyOf()
            val w = s.wageBudget!!
            s.setMoney(w, SaveFile.MAX_WAGE, SaveFile.MAX_WAGE)
            val reread = SaveFile(s.bytes.copyOf())
            assertEquals(name, SaveFile.MAX_WAGE, reread.wageBudget!!.value)
            assertEquals(name, s.clubBudget!!.value, reread.clubBudget!!.value)
            assertOnlyChanged(original, s.bytes, w.offset until w.offset + 8)
            try {
                s.setMoney(w, SaveFile.MAX_WAGE + 1, SaveFile.MAX_WAGE)
                org.junit.Assert.fail("accepted a wage above the limit")
            } catch (e: IllegalArgumentException) {
            }
        }
        val s = load("A.dat")
        try {
            s.setMoney(s.clubBudget!!, SaveFile.MAX_MONEY + 1)
            org.junit.Assert.fail("accepted a budget above the limit")
        } catch (e: IllegalArgumentException) {
        }
        assertEquals(2_147_483_647L, SaveFile.MAX_MONEY)
    }

    /** A save cut inside the finance table still opens for attribute editing, without a budget. */
    @Test
    fun cutFinanceTableGivesNoBudget() {
        val c = load("C.dat")
        val f = c.clubBudget!!
        for (len in listOf(f.offset - 5000, f.offset + 2000)) {
            val s = try {
                SaveFile(c.bytes.copyOf(len))
            } catch (e: SaveFile.FormatException) {
                continue
            }
            assertEquals(null, s.clubBudget)
        }
    }

    @Test
    fun editTransferBudgetChangesOnlyThatField() {
        val c = load("C.dat")
        val original = c.bytes.copyOf()
        val f = c.findTransferBudget(17_742_000).single()
        c.setMoney(f, 999_000_000)
        val reread = SaveFile(c.bytes.copyOf())
        assertEquals(999_000_000L, reread.readMoney(f.offset))
        assertEquals(1, reread.findTransferBudget(999_000_000).size)
        assertOnlyChanged(original, c.bytes, f.offset until f.offset + 8)
    }

    @Test
    fun editAttributesChangesOnlyThoseBytes() {
        val s = load("C.dat")
        val original = s.bytes.copyOf()
        val d = dubravka(s)
        val base = s.attrOffset(d)
        val newValues = Attribute.values().mapIndexed { i, a -> a to (i + 3) }.toMap()
        for ((a, v) in newValues) s.setAttribute(d, a, v)
        val reread = SaveFile(s.bytes.copyOf())
        val d2 = dubravka(reread)
        for ((a, v) in newValues) assertEquals(a.label, v, reread.getAttribute(d2, a))
        val allowed = Attribute.values().flatMap { a -> a.slots.map { base + it } }.toSet()
        assertOnlyChanged(original, s.bytes, allowed)
    }

    /**
     * Relative attributes: within one player +10 raw = +1 on screen. Checked against the
     * In-Game Editor screenshots of S5 and probe saves P1-P4 (Dubravka). Values shown as 1 or
     * 20 in S5 are skipped: the real value lies beyond the screen range.
     */
    @Test
    fun relativeAttributesMatchProbeScreens() {
        val shownS5 = mapOf(
            "Aerial" to 10, "Crossing" to 3, "Dribbling" to 3, "Passing" to 10, "Shooting" to 10, "Tackling" to 15,
            "Creativity" to 3, "Decisions" to 20, "Movement" to 6, "Positioning" to 13, "Handling" to 20,
            "Kicking" to 20, "Reflexes" to 20, "Throwing" to 10,
        )
        val shownProbe = mapOf(
            "P1.dat" to mapOf("Aerial" to 10, "Crossing" to 13, "Dribbling" to 3, "Passing" to 19, "Tackling" to 19,
                "Creativity" to 13, "Movement" to 6, "Positioning" to 19, "Throwing" to 10),
            "P2.dat" to mapOf("Aerial" to 20, "Crossing" to 3, "Dribbling" to 13, "Passing" to 19, "Shooting" to 10,
                "Tackling" to 19, "Creativity" to 3, "Movement" to 13, "Positioning" to 19, "Throwing" to 10),
            "P3.dat" to mapOf("Aerial" to 20, "Crossing" to 3, "Dribbling" to 3, "Passing" to 19, "Shooting" to 15,
                "Tackling" to 15, "Creativity" to 3, "Movement" to 6, "Positioning" to 13, "Throwing" to 10),
            "P4.dat" to mapOf("Aerial" to 20, "Crossing" to 3, "Dribbling" to 3, "Passing" to 10, "Shooting" to 10,
                "Tackling" to 15, "Creativity" to 13, "Movement" to 13, "Positioning" to 19, "Throwing" to 10),
        )
        val s5 = load("S5.dat")
        val d5 = dubravka(s5)
        assertTrue(s5.isGoalkeeper(d5))
        var checked = 0
        for ((file, shown) in shownProbe) {
            val pr = load(file)
            val dp = dubravka(pr)
            for ((label, observed) in shown) {
                val a = RelativeAttribute.values().single { it.label == label }
                val before = s5.rawSlots(d5, a)
                val after = pr.rawSlots(dp, a)
                val diffs = before.indices.map { after[it] - before[it] }.toSet()
                if (diffs.size != 1) continue // Shooting with only one slot moved: weights differ
                val predicted = (shownS5.getValue(label) + diffs.single() / 10.0).coerceIn(1.0, 20.0)
                assertTrue("$file $label predicted $predicted shown $observed", Math.abs(predicted - observed) <= 1.0)
                checked++
            }
        }
        assertTrue("checked $checked", checked >= 30)
    }

    @Test
    fun setRelativeAttributeChangesOnlyItsSlots() {
        val s = load("S5.dat")
        val original = s.bytes.copyOf()
        val d = dubravka(s)
        val base = s.attrOffset(d)
        // Creativity shown 3, set to 13: -50 -> 50
        val cre = RelativeAttribute.CREATIVITY
        s.writeRaw(d, cre, SaveFile.shiftRaw(s.rawSlots(d, cre), 13 - 3))
        // Shooting has two slots; both move by the same amount
        val sho = RelativeAttribute.SHOOTING
        s.writeRaw(d, sho, SaveFile.shiftRaw(s.rawSlots(d, sho), 5))
        val reread = SaveFile(s.bytes.copyOf())
        val d2 = dubravka(reread)
        assertEquals(50, reread.rawSlots(d2, cre).single())
        assertEquals(listOf(50, 50), reread.rawSlots(d2, sho).toList())
        assertOnlyChanged(original, s.bytes, listOf(base + 22, base + 3, base + 4))
    }

    @Test
    fun relativeShiftStaysInSafeRange() {
        assertEquals(listOf(-30, 20), SaveFile.shiftRaw(intArrayOf(-50, 0), 2).toList())
        assertEquals(listOf(120), SaveFile.shiftRaw(intArrayOf(115), 1).toList())
        assertTrue(SaveFile.shiftClamps(intArrayOf(115), 1))
        assertEquals(false, SaveFile.shiftClamps(intArrayOf(110), 1))
        // already beyond the range: never moves the wrong way
        assertEquals(listOf(-128), SaveFile.shiftRaw(intArrayOf(-128), -1).toList())
        assertEquals(listOf(-118), SaveFile.shiftRaw(intArrayOf(-128), 1).toList())
        assertEquals(listOf(-120), SaveFile.shiftRaw(intArrayOf(0), -100).toList())
        assertEquals(listOf(120), SaveFile.shiftRaw(intArrayOf(0), Int.MAX_VALUE).toList())
        assertEquals(listOf(-128, 125), SaveFile.shiftRaw(intArrayOf(-128, 125), 0).toList())
        assertEquals(false, SaveFile.shiftClamps(intArrayOf(-128), 0))
        val s = load("S5.dat")
        val d = dubravka(s)
        try {
            s.writeRaw(d, RelativeAttribute.CREATIVITY, intArrayOf(121))
            org.junit.Assert.fail("accepted raw 121")
        } catch (e: IllegalArgumentException) {
        }
        // a slot the game left outside the safe range may stay as it is while the other slot moves
        val sho = RelativeAttribute.SHOOTING
        val o = s.attrOffset(d)
        s.bytes[o + 3] = (-128).toByte()
        s.writeRaw(d, sho, intArrayOf(-128, 30))
        assertEquals(listOf(-128, 30), s.rawSlots(d, sho).toList())
        val almiron = s.players.single { it.name == "Miguel Almirón" }
        assertEquals(false, s.isGoalkeeper(almiron))
    }

    /** Files that are not FMM saves must be rejected with an exception, never crash or hang. */
    @Test
    fun rejectsNonSaveFiles() {
        val junk = listOf(
            ByteArray(0),
            ByteArray(100),
            ByteArray(4096) { 0xFF.toByte() },
            ByteArray(1_000_000) { (it * 31 + 7).toByte() },
            "PK\u0003\u0004 not a save".toByteArray() + ByteArray(5000),
        )
        for (b in junk) {
            try {
                SaveFile(b)
                org.junit.Assert.fail("accepted junk of ${b.size} bytes")
            } catch (e: IllegalArgumentException) {
            } catch (e: SaveFile.FormatException) {
            }
        }
    }

    /** A save cut short (e.g. incomplete copy) must also be rejected cleanly. */
    @Test
    fun rejectsTruncatedSave() {
        val c = load("C.dat")
        for (len in listOf(0x130, 500_000, 2_000_000)) {
            try {
                SaveFile(c.bytes.copyOf(len))
                org.junit.Assert.fail("accepted truncated save of $len bytes")
            } catch (e: SaveFile.FormatException) {
            } catch (e: IllegalArgumentException) {
            }
        }
    }

    private fun assertOnlyChanged(before: ByteArray, after: ByteArray, allowed: Iterable<Int>) {
        val ok = allowed.toSet()
        assertEquals(before.size, after.size)
        for (i in before.indices) {
            if (before[i] != after[i]) assertTrue("unexpected change at $i", i in ok)
        }
    }
}
