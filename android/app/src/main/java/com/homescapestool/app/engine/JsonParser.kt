package com.homescapestool.app.engine

/**
 * A tiny dependency-free JSON reader for save VALUES.
 *
 * The engine patches bytes and never re-serializes; this parser exists only to
 * *inspect* a value that is already in the save (a tagged `{"t":"ds","v":…}`
 * wrapper, a shop row, a season effect). It is deliberately separate from
 * [JsonSpan], which stays the only thing that ever produces write offsets.
 */
object JsonParser {

    fun parse(text: String): Any? {
        val p = Cursor(text.trim())
        val v = p.value()
        p.skipWs()
        if (!p.done()) throw SaveError("trailing characters in JSON value")
        return v
    }

    /** Unwrap a Playrix tagged value `{"t":"…","v":…}` to its payload. */
    fun unwrap(v: Any?): Any? {
        if (v !is Map<*, *>) return v
        if (v.size != 2 || !v.containsKey("t") || !v.containsKey("v")) return v
        val inner = v["v"]
        if (inner is String && inner.trimStart().startsWith("{") || inner is String && inner.trimStart().startsWith("[")) {
            return try { parse(inner) } catch (_: Exception) { inner }
        }
        return inner
    }

    private class Cursor(val s: String) {
        var i = 0

        fun done() = i >= s.length

        fun skipWs() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(): Any? {
            skipWs()
            if (i >= s.length) throw SaveError("unexpected end of JSON value")
            return when (s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> num()
            }
        }

        private fun expect(word: String) {
            if (!s.startsWith(word, i)) throw SaveError("malformed JSON at $i")
            i += word.length
        }

        private fun obj(): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            i++ // {
            skipWs()
            if (i < s.length && s[i] == '}') { i++; return out }
            while (true) {
                skipWs()
                val k = str()
                skipWs()
                if (i >= s.length || s[i] != ':') throw SaveError("expected ':'")
                i++
                // Playrix empty value: "k":, or "k":}
                skipWs()
                if (i < s.length && (s[i] == ',' || s[i] == '}')) {
                    out[k] = null
                } else {
                    out[k] = value()
                }
                skipWs()
                if (i >= s.length) throw SaveError("unterminated object")
                when (s[i]) {
                    ',' -> { i++; continue }
                    '}' -> { i++; return out }
                    else -> throw SaveError("expected ',' or '}' at $i")
                }
            }
        }

        private fun arr(): List<Any?> {
            val out = ArrayList<Any?>()
            i++ // [
            skipWs()
            if (i < s.length && s[i] == ']') { i++; return out }
            while (true) {
                out.add(value())
                skipWs()
                if (i >= s.length) throw SaveError("unterminated array")
                when (s[i]) {
                    ',' -> { i++; continue }
                    ']' -> { i++; return out }
                    else -> throw SaveError("expected ',' or ']' at $i")
                }
            }
        }

        private fun str(): String {
            if (s[i] != '"') throw SaveError("expected string at $i")
            i++
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i]
                if (c == '"') { i++; return sb.toString() }
                if (c == '\\' && i + 1 < s.length) {
                    i++
                    when (val e = s[i]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (i + 4 < s.length) {
                                sb.append(s.substring(i + 1, i + 5).toInt(16).toChar())
                                i += 4
                            }
                        }
                        else -> sb.append(e)
                    }
                    i++
                    continue
                }
                sb.append(c)
                i++
            }
            throw SaveError("unterminated string")
        }

        private fun num(): Number {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '-' || s[i] == '+' || s[i] == '.' || s[i] == 'e' || s[i] == 'E')) i++
            if (start == i) throw SaveError("malformed number at $i")
            val text = s.substring(start, i)
            return text.toLongOrNull() ?: text.toDoubleOrNull() ?: throw SaveError("bad number $text")
        }
    }
}
