package com.homescapestool.app.engine

/** Any engine refusal, with the operator-facing message. */
class SaveError(message: String) : Exception(message)

/**
 * A decoded save plus the edits staged against it.
 *
 * Port of `src/engine/savegame.ts`: all writes are byte splices into the
 * original buffer, never a re-serialization. `set` replaces a value span;
 * `create` inserts a new member into an existing object. Multiple creates
 * under the same parent are coalesced into one insertion.
 */
class SaveGame(val raw: ByteArray) {

    val index: JsonSpan.Index = JsonSpan.scan(raw)

    private data class Edit(val start: Int, val end: Int, val bytes: ByteArray)

    private val edits = ArrayList<Edit>()
    private val inserts = LinkedHashMap<Int, MutableList<String>>()
    private val createdPaths = HashSet<String>()

    /**
     * Staged values. The desktop engine's `set()` mutates its in-memory model,
     * so a read after a write sees the new number — that is exactly what the
     * integrity refresh depends on (derive `CeReas_R4` from the NEW stars).
     * Here the bytes are never touched until `commit()`, so staged values live
     * in this overlay and every read consults it first.
     */
    private val overlay = HashMap<String, Any?>()

    fun has(path: String): Boolean = overlay.containsKey(path) || index.members.containsKey(path)

    fun paths(): List<String> = index.order

    fun children(path: String): List<String> = index.children[path] ?: emptyList()

    fun member(path: String): JsonSpan.Member =
        index.members[path] ?: throw SaveError("no such field: $path")

    fun typeOf(path: String): String = member(path).type

    /** Byte offset range of a member's value. */
    fun span(path: String): IntRange {
        val m = member(path)
        return m.valStart until m.valEnd
    }

    fun rawText(path: String): String {
        if (overlay.containsKey(path)) {
            return Json.encode(overlay[path]).toString(Charsets.UTF_8)
        }
        val m = member(path)
        return JsonSpan.decodeRawUtf8(raw, m.valStart, m.valEnd)
    }

    fun number(path: String): Long {
        if (overlay.containsKey(path)) {
            val v = overlay[path]
            return when (v) {
                is Number -> v.toLong()
                is String -> v.toLongOrNull() ?: 0L
                else -> 0L
            }
        }
        val m = member(path)
        if (m.type == "number") {
            val text = JsonSpan.decodeRawUtf8(raw, m.valStart, m.valEnd)
            return text.toLongOrNull()
                ?: text.toDoubleOrNull()?.toLong()
                ?: throw SaveError("$path is not a number")
        }
        if (m.type == "object") {
            // Tagged Playrix value: {"t":"i64","v":"5"}
            val v = "$path.v"
            if (has(v)) return number(v)
        }
        if (m.type == "string") return rawText(path).trim('"').toLongOrNull() ?: 0L
        throw SaveError("$path is not a number")
    }

    fun string(path: String): String {
        if (overlay.containsKey(path)) return overlay[path]?.toString() ?: ""
        val m = member(path)
        val text = rawText(path)
        if (m.type != "string") return text
        return unquoteJson(text)
    }

    /** Stage a write to an existing field. */
    fun set(path: String, value: Any?) {
        val m = member(path)
        if (createdPaths.contains(path)) {
            throw SaveError("$path was created in this batch; stage it once")
        }
        overlay[path] = value
        edits.add(Edit(m.valStart, m.valEnd, Json.encode(value)))
    }

    /**
     * Stage insertion of a NEW member. The parent is the deepest EXISTING
     * object on the path, so Playrix's literal dotted keys work:
     * `Currency.SSPProcedure46Points.amount` goes in as one literal member of
     * `Currency`, not as a nested `{SSPProcedure46Points:{amount:…}}`.
     */
    fun create(path: String, value: Any?) {
        if (has(path)) throw SaveError("$path already exists")
        if (!createdPaths.add(path)) throw SaveError("$path already staged")

        var parentPath = ""
        var cut = path.length
        while (true) {
            val dot = path.lastIndexOf('.', cut - 1)
            if (dot < 0) break
            val cand = path.substring(0, dot)
            if (has(cand)) {
                if (typeOf(cand) != "object") {
                    throw SaveError("$cand is not an object; cannot add ${path.substring(dot + 1)}")
                }
                parentPath = cand
                break
            }
            cut = dot
        }
        val key = if (parentPath.isEmpty()) path else path.substring(parentPath.length + 1)
        val parent = if (parentPath.isEmpty()) null else member(parentPath)

        val kids = children(parentPath)
        val anchor: Int = if (kids.isNotEmpty()) {
            // After the last member's value. An EMPTY value (`"k":,`) has
            // valStart == valEnd, which is still a safe anchor.
            member(kids.last()).valEnd
        } else if (parent != null) {
            parent.valStart + 1
        } else {
            throw SaveError("cannot create a root member in an empty save")
        }
        val text = (if (kids.isNotEmpty()) ",\"" else "\"") + escapeJson(key) + "\":" +
            String(Json.encode(value), Charsets.UTF_8)
        inserts.getOrPut(anchor) { ArrayList() }.add(text)
        overlay[path] = value
    }

    /** Write a value into `path`, creating the leaf when the save lacks it. */
    fun setOrCreate(path: String, value: Any?) {
        if (has(path)) set(path, value) else create(path, value)
    }

    /** Append one element to an EXISTING array (the cards album, lists). */
    fun append(path: String, value: Any?) {
        val m = member(path)
        if (m.type != "array") throw SaveError("$path is not an array")
        val kids = children(path)
        val payload = String(Json.encode(value), Charsets.UTF_8)
        if (kids.isEmpty()) {
            // First element lands right after `[`; later ones need the comma.
            val at = inserts.getOrPut(m.valStart + 1) { ArrayList() }
            at.add(if (at.isEmpty()) payload else ",$payload")
        } else {
            inserts.getOrPut(member(kids.last()).valEnd) { ArrayList() }.add(",$payload")
        }
    }

    /** Parsed JSON of a member's current value (reads staged values too). */
    fun value(path: String): Any? = JsonParser.parse(rawText(path))

    /**
     * A member's value with Playrix's `{"t":"…","v":…}` wrapper removed — what
     * the desktop `field().value` returns.
     */
    fun fieldValue(path: String): Any? = JsonParser.unwrap(value(path))

    /** Number of elements in an array indexed as `path[0..]`. */
    fun arrayCount(path: String): Int {
        if (!has(path)) return 0
        if (typeOf(path) != "array") return 0
        var n = 0
        while (has("$path[$n]")) n++
        return n
    }

    /** True when at least one edit is staged. */
    fun isDirty(): Boolean = edits.isNotEmpty() || inserts.isNotEmpty()

    /** Apply every staged edit; returns the new plain-JSON bytes. */
    fun commit(): ByteArray {
        if (!isDirty()) return raw.copyOf()
        val all = ArrayList<Edit>(edits.size + inserts.size)
        all.addAll(edits)
        for ((offset, parts) in inserts) {
            val text = parts.joinToString("")
            all.add(Edit(offset, offset, text.toByteArray(Charsets.UTF_8)))
        }
        all.sortByDescending { it.start }

        var out = raw
        var lastStart = Int.MAX_VALUE
        for (e in all) {
            if (e.end > lastStart) throw SaveError("overlapping edits — refusing to patch")
            val next = ByteArray(out.size - (e.end - e.start) + e.bytes.size)
            System.arraycopy(out, 0, next, 0, e.start)
            System.arraycopy(e.bytes, 0, next, e.start, e.bytes.size)
            System.arraycopy(out, e.end, next, e.start + e.bytes.size, out.size - e.end)
            out = next
            lastStart = e.start
        }
        return out
    }

    private fun unquoteJson(text: String): String {
        if (text.length < 2) return text
        if (text.first() != '"') return text
        val sb = StringBuilder(text.length)
        var i = 1
        val end = text.length - 1
        while (i < end) {
            val c = text[i]
            if (c == '\\' && i + 1 < end) {
                i++
                when (val e = text[i]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'u' -> {
                        if (i + 4 < end) {
                            val hex = text.substring(i + 1, i + 5)
                            sb.append(hex.toInt(16).toChar())
                            i += 4
                        }
                    }
                    else -> sb.append(e)
                }
            } else {
                sb.append(c)
            }
            i++
        }
        return sb.toString()
    }

    companion object {
        fun escapeJson(s: String): String {
            val sb = StringBuilder(s.length + 8)
            for (c in s) {
                when (c) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    else -> if (c.code < 0x20) sb.append("\\u%04x".format(c.code)) else sb.append(c)
                }
            }
            return sb.toString()
        }
    }
}

/**
 * Minimal JSON value encoder. Numbers never use exponent notation — the game
 * writes plain integers and one exponent would change the value's type.
 */
object Json {
    fun encode(value: Any?): ByteArray {
        val sb = StringBuilder()
        write(sb, value)
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun write(sb: StringBuilder, value: Any?) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (value) "true" else "false")
            is Int -> sb.append(value)
            is Long -> sb.append(value)
            is Short -> sb.append(value)
            is Byte -> sb.append(value)
            is Float -> sb.append(num(value.toDouble()))
            is Double -> sb.append(num(value))
            is String -> sb.append('"').append(SaveGame.escapeJson(value)).append('"')
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) sb.append(',')
                    first = false
                    sb.append('"').append(SaveGame.escapeJson(k.toString())).append("\":")
                    write(sb, v)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                var first = true
                for (v in value) {
                    if (!first) sb.append(',')
                    first = false
                    write(sb, v)
                }
                sb.append(']')
            }
            else -> sb.append('"').append(SaveGame.escapeJson(value.toString())).append('"')
        }
    }

    private fun num(d: Double): String =
        if (d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 9.0E15) d.toLong().toString()
        else d.toString()
}
