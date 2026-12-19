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
        // Not yet confirmed by a Club Finances screenshot from this career.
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
