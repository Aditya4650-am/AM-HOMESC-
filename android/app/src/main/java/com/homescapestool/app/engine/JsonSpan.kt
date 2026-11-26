package com.homescapestool.app.engine

/**
 * Byte-level, position-tracking JSON scanner for Homescapes `SaveGame.db`.
 *
 * Ported 1:1 from the Windows engine (`src/engine/json-span.ts`). The rules are
 * hard requirements:
 *   1. NEVER re-serialize. A round-trip through a JSON library loses data and
 *      changes Playrix's own formatting. We only ever splice raw bytes.
 *   2. Work on bytes. Character offsets are useless for editing.
 *   3. Record the exact span of every member so one field can be edited
 *      without disturbing a single byte elsewhere.
 *
 * Playrix also writes EMPTY values (`"key":,`) for datastores it holds without
 * a value; its own parser reads that as null. We record a zero-width null so
 * the rest of the document stays readable.
 */
object JsonSpan {

    class Member(
        val path: String,
        val keyStart: Int,
        val keyEnd: Int,
        val valStart: Int,
        val valEnd: Int,
        val type: String,
        val parent: String,
    )

    class Index(
        val members: LinkedHashMap<String, Member>,
        val order: MutableList<String>,
        val children: MutableMap<String, MutableList<String>>,
        val rootEnd: Int,
        val rootType: String,
    )

    private const val QUOTE = 0x22
    private const val BACKSLASH = 0x5c
    private const val OPEN_BRACE = 0x7b
    private const val CLOSE_BRACE = 0x7d
    private const val OPEN_BRACKET = 0x5b
    private const val CLOSE_BRACKET = 0x5d
    private const val COLON = 0x3a
    private const val COMMA = 0x2c

    fun isWs(c: Int): Boolean = c == 0x20 || c == 0x09 || c == 0x0a || c == 0x0d

    fun firstValueByte(b: ByteArray, from: Int): Int {
        var i = from
        while (i < b.size && isWs(b[i].toInt())) i++
        if (i >= b.size) throw SaveError("unexpected end of document")
        return i
    }

    private fun scanString(b: ByteArray, start: Int): Int {
        var i = start
        if (b[i].toInt() != QUOTE) throw SaveError("expected string")
        i++
        while (i < b.size) {
            val c = b[i].toInt()
            if (c == BACKSLASH) { i += 2; continue }
            if (c == QUOTE) return i + 1
            i++
        }
        throw SaveError("unterminated string")
    }

    private fun scanNumber(b: ByteArray, start: Int): Int {
        var j = start
        while (j < b.size) {
            val c = b[j].toInt()
            val ok = (c in 0x30..0x39) || c == 0x2d || c == 0x2b || c == 0x2e || c == 0x65 || c == 0x45
            if (!ok) break
            j++
        }
        if (j == start) throw SaveError("malformed number")
        return j
    }

    private fun matchKeyword(b: ByteArray, i: Int, kw: String): Boolean {
        if (i + kw.length > b.size) return false
        for (k in kw.indices) if (b[i + k].toInt() != kw[k].code) return false
        return true
    }

    private fun joinPath(parent: String, key: String): String =
        if (parent.isEmpty()) key else "$parent.$key"

    fun scan(raw: ByteArray): Index {
        val members = LinkedHashMap<String, Member>()
        val order = ArrayList<String>()
        val children = LinkedHashMap<String, MutableList<String>>()

        fun record(m: Member) {
            members[m.path] = m
            order.add(m.path)
            children.getOrPut(m.parent) { ArrayList() }.add(m.path)
        }

        // Returns endExclusive and the value type.
        fun scanValue(start: Int, path: String, parent: String): Pair<Int, String> {
            val i = firstValueByte(raw, start)
            val c = raw[i].toInt()

            if (c == OPEN_BRACE) {
                var j = firstValueByte(raw, i + 1)
                if (raw[j].toInt() == CLOSE_BRACE) return (j + 1) to "object"
                while (true) {
                    j = firstValueByte(raw, j)
                    if (raw[j].toInt() == CLOSE_BRACE) return (j + 1) to "object"
                    if (raw[j].toInt() != QUOTE) throw SaveError("expected object key")
                    val keyStart = j
                    val keyEnd = scanString(raw, j)
                    val key = decodeRawUtf8(raw, keyStart + 1, keyEnd - 1)
                    val cpath = joinPath(path, key)
                    j = firstValueByte(raw, keyEnd)
                    if (raw[j].toInt() != COLON) throw SaveError("expected ':'")
                    val vstart = firstValueByte(raw, j + 1)
                    val empty = raw[vstart].toInt() == COMMA || raw[vstart].toInt() == CLOSE_BRACE
                    val vend: Pair<Int, String> = if (empty) vstart to "null"
                        else scanValue(vstart, cpath, path)
                    record(Member(cpath, keyStart, keyEnd, vstart, vend.first, vend.second, path))
                    j = firstValueByte(raw, vend.first)
                    if (raw[j].toInt() == COMMA) { j++; continue }
                    if (raw[j].toInt() == CLOSE_BRACE) return (j + 1) to "object"
                    throw SaveError("expected ',' or '}'")
                }
            }

            if (c == OPEN_BRACKET) {
                var j = firstValueByte(raw, i + 1)
                if (raw[j].toInt() == CLOSE_BRACKET) return (j + 1) to "array"
                var idx = 0
                while (true) {
                    val cpath = "$path[$idx]"
                    val vstart = firstValueByte(raw, j)
                    val vend = scanValue(vstart, cpath, path)
                    record(Member(cpath, -1, -1, vstart, vend.first, vend.second, path))
                    j = firstValueByte(raw, vend.first)
                    if (raw[j].toInt() == COMMA) { j++; idx++; continue }
                    if (raw[j].toInt() == CLOSE_BRACKET) return (j + 1) to "array"
                    throw SaveError("expected ',' or ']'")
                }
            }

            if (c == QUOTE) return scanString(raw, i) to "string"
            if (c == 0x2d || (c in 0x30..0x39)) return scanNumber(raw, i) to "number"
            if (matchKeyword(raw, i, "true")) return (i + 4) to "true"
            if (matchKeyword(raw, i, "false")) return (i + 5) to "false"
            if (matchKeyword(raw, i, "null")) return (i + 4) to "null"
            throw SaveError("unexpected byte 0x" + c.toString(16))
        }

        val root = scanValue(0, "", "")
        return Index(members, order, children, root.first, root.second)
    }

    fun decodeRawUtf8(b: ByteArray, start: Int, end: Int): String =
        String(b, start, end - start, Charsets.UTF_8)
}
