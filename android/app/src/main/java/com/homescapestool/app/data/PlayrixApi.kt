package com.homescapestool.app.data

import com.homescapestool.app.device.RootShell
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Playrix's own card API — the same live SendBox path the desktop client uses,
 * so a delivered card pops the genuine "card received" popup on the recipient's
 * account instead of being a local-only edit.
 *
 * Credentials:
 *   1. read the install's advertising id from GMS prefs (root),
 *   2. `GetSaveAndRegister` → save token + save id + versions,
 *   3. every call is signed with HMAC-SHA1 over the exact JSON body
 *      (`x-signature`) and carries `hs-token`.
 *
 * Nothing here reads or writes the save file.
 */
class PlayrixApi {

    class ApiError(message: String) : Exception(message)

    data class Credentials(
        val cityId: String,
        val token: String,
        val bver: String,
        val fver: String,
        val name: String,
        val level: Int,
    )

    /** One card delivery result, as reported to the operator. */
    data class SendResult(val ok: Boolean, val status: String, val error: String?)

    private var cached: Credentials? = null

    fun cachedCredentials(): Credentials? = cached

    /** Read the install's advertising id (GMS prefs, multiple known paths). */
    fun deviceAdvertisingId(): String {
        val candidates = listOf(
            "/data/data/com.google.android.gms/shared_prefs/adid_settings.xml",
            "/data/user/0/com.google.android.gms/shared_prefs/adid_settings.xml",
        )
        val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        for (path in candidates) {
            val r = RootShell.run("cat '$path'", 20_000)
            if (!r.ok || r.out.isEmpty()) continue
            val text = String(r.out, Charsets.UTF_8)
            Regex("name=\"adid_key\"\\s+value=\"([0-9a-fA-F-]{32,36})\"").find(text)?.let {
                return it.groupValues[1]
            }
            uuid.find(text)?.let { return it.value }
        }
        // Ask the device where the file is (GMS may live under another user).
        val found = RootShell.text("find /data -name adid_settings.xml 2>/dev/null", 30_000)
        for (path in found.lines().map { it.trim() }.filter { it.startsWith("/") }) {
            val r = RootShell.run("cat '$path'", 20_000)
            if (!r.ok || r.out.isEmpty()) continue
            val text = String(r.out, Charsets.UTF_8)
            Regex("name=\"adid_key\"\\s+value=\"([0-9a-fA-F-]{32,36})\"").find(text)?.let {
                return it.groupValues[1]
            }
            uuid.find(text)?.let { return it.value }
        }
        throw ApiError(
            "Could not read the device advertising id. Open Homescapes once on this " +
                "rooted device, then try again."
        )
    }

    /** Register the account and keep the token in memory only. */
    fun register(): Credentials {
        cached?.let { return it }
        val deviceId = deviceAdvertisingId()
        val body = JSONObject()
            .put("bver", BVER)
            .put("deviceId", deviceId)
            .put("gver", GVER)
            .put("platform", "g")
            .put("pver", PVER)
            .put("ts", System.currentTimeMillis() / 1000.0)
        val resp = post("GetSaveAndRegister", body, token = null, saveId = null, bver = BVER)
        val saves = resp.optJSONObject("result")?.optJSONArray("saves")
            ?: throw ApiError("Playrix knows no save for this device — open Homescapes once, then retry")
        if (saves.length() == 0) {
            throw ApiError("Playrix knows no save for this device — open Homescapes once, then retry")
        }
        var best: JSONObject? = null
        for (i in 0 until saves.length()) {
            val s = saves.optJSONObject(i) ?: continue
            if (best == null || s.optLong("updAt") > best!!.optLong("updAt")) best = s
        }
        val save = best ?: throw ApiError("Playrix returned no usable save")
        val token = save.optString("token")
        val city = save.optString("saveId")
        if (token.isBlank() || city.isBlank()) throw ApiError("Playrix returned a save without a token — retry")

        val creds = Credentials(
            cityId = city,
            token = token,
            bver = save.optString("bver").ifBlank { BVER },
            fver = save.optString("fver").ifBlank { GVER },
            name = save.optString("name"),
            level = save.optInt("plevel"),
        )
        cached = creds
        return creds
    }

    /** Confirm the freshly minted token is accepted before the first send. */
    fun checkToken(creds: Credentials): Boolean {
        val body = JSONObject()
            .put("dkey", "SaveGame.db")
            .put("saveId", creds.cityId)
            .put("sources", JSONArray().put("deviceId"))
        return runCatching {
            post("FetchSave", body, creds.token, creds.cityId, creds.bver)
            true
        }.getOrDefault(false)
    }

    /**
     * Deliver one card through SaveBox. `box` is the object Playrix stores on
     * the RECIPIENT, exactly as the desktop client builds it.
     */
    fun sendCard(creds: Credentials, toCityId: String, cardId: String): SendResult {
        if (!Regex("card_\\d{2,3}").matches(cardId)) return SendResult(false, "error", "bad card id $cardId")
        if (!Regex("[A-Za-z0-9]{4,24}").matches(toCityId)) return SendResult(false, "error", "bad recipient id $toCityId")

        val num = Regex("(\\d+)").find(cardId)!!.groupValues[1].toInt()
        val box = JSONObject()
            .put("afg", 0)
            .put("bt", 5)
            .put("cardId", cardId)
            .put("colId", COL_ID)
            .put("friendType", "friend")
            .put(
                "from",
                JSONObject()
                    .put("avatarId", "17")
                    .put("avatarStyle", "default")
                    .put("badgeId", "default")
                    .put("frameId", "dragon_nest_frame_1")
                    .put("name", creds.name)
            )
            .put("seed", (100_000_000 + (Math.random() * 899_999_999).toLong()).toString())
            .put("sendCounter", 1)
            .put("sendType", "collection")
            .put("setId", "set_" + ((num - 1) / 10 + 1).toString().padStart(2, '0'))
            .put("si", creds.cityId)

        val body = JSONObject()
            .put("saveId", creds.cityId)
            .put("to_saveId", toCityId)
            .put("box", box.toString())

        var last: SendResult? = null
        for (attempt in 0..2) {
            try {
                val resp = post("SaveBox", body, creds.token, creds.cityId, creds.bver, query = "cityId=${creds.cityId}")
                val result = resp.opt("result")
                return when {
                    result is JSONObject -> SendResult(true, "sent", null)
                    result == null || resp.has("result") && resp.isNull("result") ->
                        SendResult(true, "rejected", "recipient city does not exist")
                    else -> SendResult(false, "error", resp.toString().take(160))
                }
            } catch (e: HttpError) {
                last = SendResult(false, "error", e.message)
                if (e.code == 403 && attempt < 2) {
                    Thread.sleep(900L * (attempt + 1))
                    continue
                }
                return SendResult(false, "error", "HTTP ${e.code}: ${e.body.take(160)}")
            }
        }
        return last ?: SendResult(false, "error", "unknown")
    }

    /* ------------------------------------------------------------ transport -- */

    private class HttpError(val code: Int, val body: String) : Exception("HTTP $code")

    private val macKey = "0*~O*2V35NzUDNtS1vhnZfDNtHRv@@".toByteArray(Charsets.UTF_8)

    private fun signature(body: String): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(macKey, "HmacSHA1"))
        val digest = mac.doFinal(body.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun post(
        endpoint: String,
        body: JSONObject,
        token: String?,
        saveId: String?,
        bver: String,
        query: String = "",
    ): JSONObject {
        val json = body.toString()
        var url = "https://$HOST/api/1/$endpoint?bver=$bver"
        if (!saveId.isNullOrBlank()) url += "&saveId=$saveId"
        if (query.isNotBlank()) url += "&$query"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-request-id", UUID.randomUUID().toString())
            setRequestProperty("x-signature", signature(json))
            setRequestProperty("x-version", GVER)
            setRequestProperty("user-agent", "okhttp/3.12.13")
            if (!token.isNullOrBlank()) setRequestProperty("hs-token", token)
        }
        return try {
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw HttpError(code, text)
            JSONObject(text)
        } catch (e: HttpError) {
            throw e
        } catch (e: Exception) {
            throw ApiError("Cannot reach Playrix (${e.javaClass.simpleName})")
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val HOST = "homescapes.playrix.com"
        const val BVER = "9.2.601.10100292"
        const val GVER = "9.2.5"
        const val PVER = "F31A29B4"
        const val COL_ID = "CardsCollection7"

        /** Reject obviously invalid ids before a network round-trip. */
        fun validCityId(id: String) = Regex("[A-Za-z0-9]{4,24}").matches(id)
    }
}
