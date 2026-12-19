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

    fun setMoney(field: MoneyField, value: Long) {
        require(value in 0..MAX_MONEY) { "Amount must be 0 - $MAX_MONEY" }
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
        const val MAX_MONEY = 2_000_000_000L
        private val TITLE = Regex("""(\S+) - (.+) \((.+)\)""")
    }
}
