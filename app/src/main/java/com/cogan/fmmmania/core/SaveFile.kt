package com.cogan.fmmmania.core

/**
 * Reader/writer for Football Manager Mobile 2020 save files (fm_save*.dat).
 *
 * Format findings are documented in docs/format-save.md. Short version:
 * - no compression, no encryption, no checksum; little-endian
 * - 0x000: save title ("1/7/19 - Name (Club)"), NUL padded
 * - 0x123: u32 count + length-prefixed (u32) name strings
 * - person table: 90-byte records, u32 person index (1-based) at +0,
 *   date of birth (u16 day-of-year, u16 year) at +20, u32 attribute index at +55
 * - attribute table: 78-byte records, u32 index (0-based) at +0, attribute bytes from +8
 * - name cache near the end of the file: full name, first, last, display name,
 *   club, division, then the person index 79 bytes after the division string
 * - club records: 8 x FF, u32 club index, u32 club id, full name, NUL, short name
 * - club finance table: u32 club count, 34 x 00, then one entry per club index
 *   (index 1 first). Entry = 51 bytes, or 117 bytes when byte +14 is 1; the
 *   Transfer Budget is the i64 at +15 (51-byte entry) or +81 (117-byte entry)
 *
 * All edits are done in place on a copy of the bytes; the file length never changes.
 */
class SaveFile(val bytes: ByteArray) {

    val title: String
    var gameDate: String? = null
        private set
    var managerName: String? = null
        private set
    /** Club name from the save title, e.g. "Newcastle"; matches the club names in the name cache. */
    var managedClub: String? = null
        private set
    val personBase: Int
    val personCount: Int
    val attrBase: Int
    val attrCount: Int
    val players: List<Player>
    /** The managed club's record, matched by the short name in the title (null if not found). */
    val club: Club?
    /** Transfer Budget of the managed club, found without user input (null if not found). */
    val clubBudget: MoneyField?
    /** Why [clubBudget] is null, or how it was found; written to the app log. */
    val clubBudgetNote: String
    /** Weekly Wage Budget of the managed club (null if not found). */
    val wageBudget: MoneyField?

    init {
        require(bytes.size > 0x200) { "File too small to be an FMM 2020 save" }
        val rawTitle = readCString(0, 0xF8)
        // Byte 31 is sometimes '~' after the closing parenthesis; keep the title up to ')'.
        title = rawTitle.lastIndexOf(')').let { if (it >= 0) rawTitle.substring(0, it + 1) else rawTitle }
        TITLE.matchEntire(title)?.let {
            gameDate = it.groupValues[1]
            managerName = it.groupValues[2]
            managedClub = it.groupValues[3]
        }
        val namesEnd = skipNamesTable()
        personBase = findSequentialTable(namesEnd, PERSON_STRIDE, firstIndex = 1)
            ?: throw FormatException("Person table not found")
        personCount = countSequential(personBase, PERSON_STRIDE, 1)
        val personEnd = personBase + personCount * PERSON_STRIDE
        attrBase = findSequentialTable(personEnd, ATTR_STRIDE, firstIndex = 0)
            ?: throw FormatException("Attribute table not found")
        attrCount = countSequential(attrBase, ATTR_STRIDE, 0)
        players = readNameCache()

        var note: String
        val fin = try {
            findFinanceTable()
        } catch (e: Exception) {
            null
        }
        club = try {
            findManagedClub(fin?.count)
        } catch (e: Exception) {
            null
        }
        clubBudget = if (fin != null && club != null && club.index in 1 until fin.count) {
            val off = fin.valueOffsets[club.index - 1]
            note = "club '${club.name}' index ${club.index} id ${club.id}; finance table count ${fin.count} at ${fin.countOffset}; " +
                "budget at $off, second value ${i64(off + 8)}"
            MoneyField(off, i64(off))
        } else {
            note = "not found: finance table=${fin?.let { "count ${it.count} at ${it.countOffset}" } ?: "missing"}, " +
                "club=${club?.let { "'${it.name}' index ${it.index}" } ?: "missing"}"
            null
        }
        clubBudgetNote = note
        wageBudget = try {
            findWageBudget()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Finds the managed club's weekly Wage Budget: 01, 60 x FF, 00 00 01 00, then the i64 value.
     * Returns null unless the layout occurs exactly once and the value is plausible.
     */
    fun findWageBudget(): MoneyField? {
        val hits = ArrayList<MoneyField>()
        val ff = 0xFF.toByte()
        val last = bytes.size - (WAGE_PREFIX + 8)
        var i = 1
        while (i <= last) {
            // test a middle byte of the FF run first so most positions are rejected quickly
            if (bytes[i + 30] == ff && bytes[i] == ff && bytes[i - 1] == 1.toByte() && isFF(i, 60) &&
                bytes[i + 60] == 0.toByte() && bytes[i + 61] == 0.toByte() &&
                bytes[i + 62] == 1.toByte() && bytes[i + 63] == 0.toByte()
            ) {
                val off = i + 64
                val v = i64(off)
                if (v in 0..Int.MAX_VALUE.toLong()) hits.add(MoneyField(off, v))
                if (hits.size > 1) return null
            }
            i++
        }
        return hits.singleOrNull()
    }

    // ---------------------------------------------------------------- clubs

    data class Club(val index: Int, val id: Int, val name: String, val shortName: String, val recordOffset: Int)

    /** Club finance table: [valueOffsets] holds the Transfer Budget offset for club index 1, 2, ... */
    class FinanceTable(val countOffset: Int, val count: Int, val valueOffsets: IntArray)

    /**
     * Finds the club finance table: u32 count, 34 zero bytes, then count-1 entries that all
     * pass [walkFinance]. Returns null unless exactly one such table exists.
     */
    fun findFinanceTable(): FinanceTable? {
        val hits = ArrayList<FinanceTable>()
        val ff = 0xFF.toByte()
        val last = bytes.size - FIN_ENTRY
        var s = 38
        while (s <= last) {
            if (bytes[s] == ff && bytes[s - 1] == 0.toByte() && isFF(s, 12) && isZero(s - 34, 34)) {
                val n = u32(s - 38)
                if (n in 100..200_000) {
                    walkFinance(s, n - 1)?.let { hits.add(FinanceTable(s - 38, n, it)) }
                }
            }
            s++
        }
        return hits.singleOrNull()
    }

    /** Walks [entries] finance entries from [start]; returns the budget offsets or null if any entry looks wrong. */
    private fun walkFinance(start: Int, entries: Int): IntArray? {
        val out = IntArray(entries)
        var p = start
        for (i in 0 until entries) {
            if (p + FIN_ENTRY_LONG > bytes.size) return null
            if (!isFF(p, 4) || bytes[p + 12] != 0.toByte() || bytes[p + 13] != 0.toByte()) return null
            when (bytes[p + 14].toInt()) {
                0 -> {
                    out[i] = p + 15
                    p += FIN_ENTRY
                }
                1 -> {
                    // embedded object: 01 00 00 00 00 + class hash, value block after it
                    if (u8(p + 15) != 1 || !isZero(p + 16, 4) || !isZero(p + 78, 3)) return null
                    out[i] = p + 81
                    p += FIN_ENTRY_LONG
                }
                else -> return null
            }
        }
        return out
    }

    /**
     * Finds the managed club's record by the short name from the title. When several clubs
     * share that short name, picks the one whose record lists the own squad's person indices.
     */
    fun findManagedClub(maxIndex: Int?): Club? {
        val short = managedClub ?: return null
        val nameBytes = short.toByteArray(Charsets.UTF_8)
        if (nameBytes.isEmpty() || nameBytes.size > 60) return null
        val needle = ByteArray(4 + nameBytes.size)
        needle[0] = nameBytes.size.toByte()
        nameBytes.copyInto(needle, 4)
        val found = LinkedHashMap<Int, Club>()
        var from = 0
        while (true) {
            val pos = indexOf(needle, from)
            if (pos < 0) break
            from = pos + 1
            if (pos < 1 || bytes[pos - 1] != 0.toByte()) continue
            for (len in 1..100) {
                val q = pos - 1 - len - 4
                if (q < 16) break
                if (u32(q) == len && isFF(q - 16, 8)) {
                    val idx = u32(q - 8)
                    val id = u32(q - 4)
                    val full = String(bytes, q + 4, len, Charsets.UTF_8)
                    if (idx >= 1 && (maxIndex == null || idx < maxIndex) && full.none { it < ' ' }) {
                        found[q - 8] = Club(idx, id, full, short, q - 8)
                    }
                    break
                }
            }
        }
        val cands = found.values.toList()
        if (cands.size <= 1) return cands.firstOrNull()
        val own = players.filter { it.club == short }.map { it.personIndex }.toHashSet()
        val scored = cands.map { it to squadRefs(it.recordOffset, own) }
        val best = scored.maxByOrNull { it.second } ?: return null
        if (best.second == 0 || scored.count { it.second == best.second } > 1) return null
        return best.first
    }

    private fun squadRefs(recordOffset: Int, own: Set<Int>): Int {
        var n = 0
        val end = minOf(recordOffset + 1000, bytes.size - 4)
        for (o in recordOffset until end) if (u32(o) in own) n++
        return n
    }

    private fun indexOf(needle: ByteArray, from: Int): Int {
        val first = needle[0]
        val last = bytes.size - needle.size
        var i = maxOf(from, 0)
        outer@ while (i <= last) {
            if (bytes[i] == first) {
                for (k in 1 until needle.size) if (bytes[i + k] != needle[k]) {
                    i++
                    continue@outer
                }
                return i
            }
            i++
        }
        return -1
    }

    // ---------------------------------------------------------------- players

    data class Player(
        val name: String,
        val club: String,
        val personIndex: Int,
        val attrIndex: Int,
        val birthDayOfYear: Int,
        val birthYear: Int,
    )

    fun attrOffset(p: Player): Int = attrBase + p.attrIndex * ATTR_STRIDE + 8

    fun getAttribute(p: Player, a: Attribute): Int {
        val base = attrOffset(p)
        val vals = a.slots.map { u8(base + it) }
        return Math.floorDiv(vals.sum(), vals.size)
    }

    fun setAttribute(p: Player, a: Attribute, value: Int) {
        require(value in 1..20) { "Attribute must be 1-20" }
        val base = attrOffset(p)
        for (s in a.slots) bytes[base + s] = value.toByte()
    }

    // Relative attributes: signed offsets, +10 = +1 on screen (see RelativeAttribute).

    /** Raw signed values of the attribute's slots. */
    fun rawSlots(p: Player, a: RelativeAttribute): IntArray {
        val base = attrOffset(p)
        return IntArray(a.slots.size) { bytes[base + a.slots[it]].toInt() }
    }

    /**
     * Writes raw signed values to the attribute's slots. A changed slot must be within
     * [RAW_MIN]..[RAW_MAX]; a slot left at its current value may be anything the game wrote.
     */
    fun writeRaw(p: Player, a: RelativeAttribute, raw: IntArray) {
        require(raw.size == a.slots.size) { "Wrong slot count for ${a.label}" }
        val base = attrOffset(p)
        for (i in raw.indices) {
            val v = raw[i]
            require(v == bytes[base + a.slots[i]].toInt() || v in RAW_MIN..RAW_MAX) { "Raw value $v out of range" }
        }
        for (i in raw.indices) bytes[base + a.slots[i]] = raw[i].toByte()
    }

    /** Goalkeeper position rating (first position byte) is 15 or more. */
    fun isGoalkeeper(p: Player): Boolean = u8(attrOffset(p) + 34) >= 15

    fun currentAbility(p: Player): Int = u16(attrOffset(p) + 51)
    fun potentialAbility(p: Player): Int = u16(attrOffset(p) + 53)

    // ---------------------------------------------------------------- money

    /** A Transfer Budget candidate: [offset] points at the 8-byte little-endian value. */
    data class MoneyField(val offset: Int, val value: Long)

    /**
     * Finds the Transfer Budget field whose value rounds to the amount shown in game
     * (the game rounds to the nearest 1,000). Uses the surrounding layout proven in
     * docs/format-save.md: 12 x FF, 3 x 00, i64 value, i64 value, 20 x 00, 12 x FF.
     */
    fun findTransferBudget(shown: Long, tolerance: Long = 1000): List<MoneyField> {
        val out = ArrayList<MoneyField>()
        var i = 12
        val last = bytes.size - (3 + 8 + 8 + 20 + 12)
        while (i < last) {
            if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte() && bytes[i + 2] == 0.toByte() &&
                isFF(i - 12, 12)
            ) {
                val v = i + 3
                val value = i64(v)
                if (value in (shown - tolerance)..(shown + tolerance) &&
                    isZero(v + 16, 20) && isFF(v + 36, 12)
                ) {
                    out.add(MoneyField(v, value))
                }
            }
            i++
        }
        return out
    }

    fun setMoney(field: MoneyField, value: Long, max: Long = MAX_MONEY) {
        require(value in 0..max) { "Amount must be 0 - $max" }
        putI64(field.offset, value)
    }

    fun readMoney(offset: Int): Long = i64(offset)

    // ---------------------------------------------------------------- internals

    private fun skipNamesTable(): Int {
        val count = u32(0x123)
        if (count <= 0 || count > 1_000_000) throw FormatException("Bad name table count $count")
        var p = 0x127
        repeat(count) {
            if (p + 4 > bytes.size) throw FormatException("Name table runs past end of file")
            val n = u32(p)
            if (n < 0 || n > 1000 || p + 4 + n > bytes.size) throw FormatException("Bad name table entry at $p")
            p += 4 + n
        }
        return p
    }

    private fun findSequentialTable(from: Int, stride: Int, firstIndex: Int): Int? {
        val end = minOf(from + 65536, bytes.size - stride * 3 - 4)
        for (o in from until end) {
            if (u32(o) == firstIndex && u32(o + stride) == firstIndex + 1 && u32(o + 2 * stride) == firstIndex + 2 &&
                u32(o + 3 * stride) == firstIndex + 3
            ) return o
        }
        return null
    }

    private fun countSequential(base: Int, stride: Int, first: Int): Int {
        var n = 0
        while (base + (n + 1) * stride <= bytes.size && u32(base + n * stride) == first + n) n++
        return n
    }

    private fun readNameCache(): List<Player> {
        val result = LinkedHashMap<Int, Player>()
        val size = bytes.size
        var i = 0
        while (i < size - 64) {
            val len = bytes[i].toInt() and 0xFF
            if (len in 3..40 && bytes[i + 1] == 0.toByte() && bytes[i + 2] == 0.toByte() && bytes[i + 3] == 0.toByte() &&
                (bytes[i + 4].toInt() and 0xFF) in 'A'.code..'Z'.code
            ) {
                val p = tryCacheEntry(i)
                if (p != null && !result.containsKey(p.personIndex)) result[p.personIndex] = p
            }
            i++
        }
        return result.values.sortedWith(compareBy({ it.club }, { it.name }))
    }

    private fun tryCacheEntry(start: Int): Player? {
        var q = start
        val s = arrayOfNulls<String>(3)
        for (k in 0 until 3) {
            val n = u32Safe(q) ?: return null
            if (n < 1 || n > 40 || q + 4 + n > bytes.size) return null
            s[k] = String(bytes, q + 4, n, Charsets.UTF_8)
            q += 4 + n
        }
        if (s[0] != s[1] + " " + s[2]) return null
        if (u32Safe(q) != 0) return null
        q += 4
        val dn = u32Safe(q) ?: return null
        if (dn < 0 || dn > 60) return null
        q += 4 + dn
        val cn = u32Safe(q) ?: return null
        if (cn < 0 || cn > 60 || q + 4 + cn > bytes.size) return null
        val club = String(bytes, q + 4, cn, Charsets.UTF_8)
        q += 4 + cn
        q += 4
        val vn = u32Safe(q) ?: return null
        if (vn < 0 || vn > 60) return null
        q += 4 + vn
        val pi = u32Safe(q + 79) ?: return null
        if (pi < 1 || pi > personCount) return null
        val pr = personBase + (pi - 1) * PERSON_STRIDE
        if (u32(pr) != pi) return null
        val ai = u32(pr + 55)
        if (ai < 0 || ai >= attrCount) return null
        if (u32(attrBase + ai * ATTR_STRIDE) != ai) return null
        return Player(s[0]!!, club, pi, ai, u16(pr + 20), u16(pr + 22))
    }

    private fun readCString(off: Int, max: Int): String {
        var e = off
        while (e < off + max && bytes[e] != 0.toByte()) e++
        return String(bytes, off, e - off, Charsets.UTF_8)
    }

    private fun isFF(off: Int, n: Int): Boolean {
        for (k in 0 until n) if (bytes[off + k] != 0xFF.toByte()) return false
        return true
    }

    private fun isZero(off: Int, n: Int): Boolean {
        for (k in 0 until n) if (bytes[off + k] != 0.toByte()) return false
        return true
    }

    fun u8(o: Int) = bytes[o].toInt() and 0xFF
    fun u16(o: Int) = u8(o) or (u8(o + 1) shl 8)
    fun u32(o: Int) = u16(o) or (u16(o + 2) shl 16)
    private fun u32Safe(o: Int): Int? = if (o >= 0 && o + 4 <= bytes.size) u32(o) else null
    fun i64(o: Int): Long = (u32(o).toLong() and 0xFFFFFFFFL) or (u32(o + 4).toLong() shl 32)
    private fun putI64(o: Int, v: Long) {
        for (k in 0 until 8) bytes[o + k] = (v ushr (8 * k)).toByte()
    }

    class FormatException(msg: String) : Exception(msg)

    companion object {
        const val PERSON_STRIDE = 90
        const val ATTR_STRIDE = 78
        /** Largest Transfer Budget; tested in game (uji_A, 19 Dec 2026). */
        const val MAX_MONEY = 2_147_483_647L
        /** Largest weekly Wage Budget: x 52 weeks stays below [MAX_MONEY]. */
        const val MAX_WAGE = 40_000_000L
        private const val WAGE_PREFIX = 64
        /** Range used for relative attributes; the game itself writes values from -120 to 55. */
        const val RAW_MIN = -120
        const val RAW_MAX = 120
        /** +10 raw = +1 on screen. */
        const val RAW_STEP = 10

        /** Raw values moved by [steps] screen points; each slot is clamped to the safe range. */
        fun shiftRaw(raw: IntArray, steps: Int): IntArray = if (steps == 0) raw.copyOf() else IntArray(raw.size) {
            val old = raw[it].toLong()
            val moved = (old + steps.toLong() * RAW_STEP).coerceIn(RAW_MIN.toLong(), RAW_MAX.toLong())
            // A value already outside the safe range never moves the wrong way.
            (if ((steps < 0 && moved > old) || (steps > 0 && moved < old)) old else moved).toInt()
        }

        /** True when [shiftRaw] had to clamp a slot, so the screen value may differ from the target. */
        fun shiftClamps(raw: IntArray, steps: Int): Boolean = steps != 0 &&
            raw.any { (it.toLong() + steps.toLong() * RAW_STEP) !in RAW_MIN.toLong()..RAW_MAX.toLong() }
        private const val FIN_ENTRY = 51
        private const val FIN_ENTRY_LONG = 117
        private val TITLE = Regex("""(\S+) - (.+) \((.+)\)""")
    }
}
