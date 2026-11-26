package com.homescapestool.app.engine

/**
 * Homescapes `SaveGame.db` container codec.
 *
 * Two shapes exist in the wild:
 *   1. Plain JSON (older exports). Fast path.
 *   2. Repeating-key XOR, period 731, no header. The key is per-INSTALL: the
 *      game regenerates it on every fresh install, so a hardcoded key always
 *      goes stale. It is recovered statistically from ciphertext alone, which
 *      is the same method the Windows engine uses (min gap >= 1.1 nats/byte on
 *      five real 9.2.101 device saves).
 *
 * A candidate plaintext must open with `{`, obey JSON object grammar right
 * after, close with `}`/`]` (ignoring trailing NULs), and be valid UTF-8.
 * Wrong-key decodes break this on byte 1, so the codec refuses rather than
 * handing back garbage.
 */
class CodecResult(
    val bytes: ByteArray,
    val trailer: ByteArray,
    val wasEncrypted: Boolean,
    val key: ByteArray?,
    val keyId: String?,
    val warning: String? = null,
)

object ContainerCodec {

    private const val PERIOD = 731
    /** Recovery only has votes for positions >= 256 (the JSON head is known). */
    private const val OFF = 256
    private const val LOGF_FLOOR = -25.0

    /** Byte log-frequencies of plaintext save JSON (see recovery-logf.ts). */
    private val LOGF = doubleArrayOf(
        -18.327062, -18.327062, -18.327062, -18.327062, -18.327062, -18.327062,
        -18.327062, -18.327062, -18.327062, -1.063193, -3.229685, -18.327062,
        -18.327062, -3.229685, -18.327062, -18.327062, -18.327062, -18.327062,
        -18.327062, -18.327062, -18.327062, -18.327062, -18.327062, -18.327062,
        -18.327062, -18.327062, -18.327062, -18.327062, -18.327062, -18.327062,
        -18.327062, -18.327062, -3.658541, -18.327062, -2.490068, -18.327062,
        -18.327062, -18.327062, -18.327062, -10.543422, -8.621965, -8.621965,
        -18.327062, -15.28254, -4.014492, -7.388595, -6.578899, -13.932613,
        -5.060285, -4.621901, -5.272119, -5.4966, -5.566182, -5.735452,
        -5.697092, -5.741933, -5.54325, -5.849281, -3.517137, -5.626168,
        -18.327062, -8.59906, -18.327062, -18.327062, -9.901765, -6.523103,
        -6.621527, -5.248523, -6.408532, -5.631058, -6.173752, -6.654052,
        -7.233888, -5.947705, -7.276474, -8.368093, -6.545477, -7.243367,
        -7.548502, -6.952698, -5.675724, -6.390301, -6.261741, -5.204777,
        -6.191085, -7.88064, -7.714038, -6.843761, -8.574339, -10.287582,
        -8.857362, -7.665085, -3.610074, -7.665085, -18.327062, -4.323015,
        -18.327062, -4.062031, -6.279159, -4.738702, -4.230742, -3.450399,
        -5.465282, -5.678482, -5.23495, -4.252315, -8.946051, -6.682574,
        -4.521581, -4.957431, -4.227877, -4.064266, -4.601278, -8.513445,
        -3.955439, -3.834848, -3.496879, -4.816636, -4.611813, -5.823032,
        -5.638005, -5.582799, -8.108727, -4.528127, -7.471897, -4.528127,
        -18.327062, -18.327062,
    )

    fun looksLikeSaveJson(b: ByteArray): Boolean {
        var i = 0
        while (i < b.size && JsonSpan.isWs(b[i].toInt())) i++
        if (i >= b.size || b[i].toInt() != 0x7b) return false
        i++
        while (i < b.size && JsonSpan.isWs(b[i].toInt())) i++
        if (i >= b.size) return false
        val c = b[i].toInt()
        if (c != 0x22 && c != 0x7d) return false
        var j = b.size - 1
        while (j > 0 && (b[j].toInt() == 0 || JsonSpan.isWs(b[j].toInt()))) j--
        val last = b[j].toInt()
        return last == 0x7d || last == 0x5d
    }

    private fun xor(raw: ByteArray, key: ByteArray): ByteArray {
        val out = ByteArray(raw.size)
        for (i in raw.indices) out[i] = (raw[i].toInt() xor key[i % key.size].toInt()).toByte()
        return out
    }

    private fun stripNul(b: ByteArray): Pair<ByteArray, ByteArray> {
        var end = b.size
        while (end > 0 && b[end - 1].toInt() == 0) end--
        if (end == b.size) return b to ByteArray(0)
        return b.copyOfRange(0, end) to b.copyOfRange(end, b.size)
    }

    /** Recover the repeating XOR key from ciphertext by byte-frequency voting. */
    fun recoverKey(raw: ByteArray): ByteArray? {
        if (raw.size < OFF + PERIOD) return null
        val key = ByteArray(PERIOD)
        val counts = DoubleArray(256)
        for (j in 0 until PERIOD) {
            counts.fill(0.0)
            var n = 0
            var i = if (j >= OFF) j else j + PERIOD
            while (i < raw.size) {
                counts[raw[i].toInt() and 0xFF]++
                n++
                i += PERIOD
            }
            if (n == 0) { key[j] = 0; continue }
            var best = 0
            var bestS = Double.NEGATIVE_INFINITY
            for (k in 0 until 128) {
                var s = 0.0
                for (c in 0 until 256) {
                    val cnt = counts[c]
                    if (cnt == 0.0) continue
                    val idx = c xor k
                    s += cnt * if (idx < 128) LOGF[idx] else LOGF_FLOOR
                }
                if (s > bestS) { bestS = s; best = k }
            }
            key[j] = best.toByte()
        }
        return key
    }

    /** Strict UTF-8 validation of a candidate body. */
    private fun isUtf8(b: ByteArray): Boolean {
        return try {
            val dec = Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            dec.decode(java.nio.ByteBuffer.wrap(b))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun decode(raw: ByteArray): CodecResult {
        // Plain JSON fast path.
        if (looksLikeSaveJson(raw)) {
            val (body, trailer) = stripNul(raw)
            return CodecResult(body, trailer, false, null, null)
        }

        val key = recoverKey(raw)
        if (key != null) {
            val decoded = xor(raw, key)
            if (looksLikeSaveJson(decoded)) {
                val (body, trailer) = stripNul(decoded)
                if (isUtf8(body)) {
                    return CodecResult(body, trailer, true, key, "recovered")
                }
            }
        }

        throw SaveError(
            "This SaveGame.db is neither plain JSON nor an XOR container this tool can " +
                "decode. It may use a scheme the desktop engine does not model."
        )
    }

    /** Re-apply the wrapper, using the exact key the container was decoded with. */
    fun encode(bytes: ByteArray, codec: CodecResult): ByteArray {
        var body = bytes
        if (codec.trailer.isNotEmpty() && !endsWith(bytes, codec.trailer)) {
            body = bytes + codec.trailer
        }
        if (!codec.wasEncrypted || codec.key == null) return body
        return xor(body, codec.key)
    }

    private fun endsWith(b: ByteArray, suffix: ByteArray): Boolean {
        if (b.size < suffix.size) return false
        for (i in suffix.indices) {
            if (b[b.size - suffix.size + i] != suffix[i]) return false
        }
        return true
    }
}
