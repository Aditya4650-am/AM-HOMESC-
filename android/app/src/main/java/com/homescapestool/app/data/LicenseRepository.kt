package com.homescapestool.app.data

import android.content.Context
import android.provider.Settings
import com.homescapestool.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * The licence client — the SAME key system as the Windows EXE.
 *
 * The EXE activates `HS-XXXXX-…` keys against
 * `POST /api/license/activate {key, deviceId}` and then sends the returned
 * opaque token as `x-hs-token` on every call. This class does exactly that,
 * against exactly that backend: no local key format, no offline bypass, no
 * hardcoded credentials. Expiry, plan, device limits and revocation are all
 * decided server-side, so a key that works in the EXE behaves identically here.
 */
class LicenseRepository(private val context: Context) {

    data class Snap(
        val plan: String,
        val expiresAt: Long,
        val remainingMs: Long,
        val status: String,
        val owner: Boolean,
        val devices: Int,
        val maxDevices: Int,
    ) {
        val active: Boolean get() = status == "active"
    }

    class LicenseError(message: String, val code: Int = 0) : Exception(message)

    private val prefs = context.getSharedPreferences("hs_licence", Context.MODE_PRIVATE)

    val baseUrl: String get() = prefs.getString("base_url", DEFAULT_BASE) ?: DEFAULT_BASE

    fun setBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        prefs.edit().putString("base_url", if (clean.isBlank()) DEFAULT_BASE else clean).apply()
    }

    val token: String? get() = prefs.getString("token", null)

    val deviceId: String by lazy {
        val stored = prefs.getString("device_id", null)
        if (!stored.isNullOrBlank()) return@lazy stored
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) {
            null
        }
        val id = "android-" + (androidId ?: UUID.randomUUID().toString().replace("-", ""))
        prefs.edit().putString("device_id", id).apply()
        id
    }

    fun cachedSnap(): Snap? {
        val raw = prefs.getString("snap", null) ?: return null
        return try {
            parseSnap(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    /** Exchange a key for a token. Throws [LicenseError] with the server's reason. */
    suspend fun activate(key: String): Snap {
        val body = JSONObject().put("key", key.trim()).put("deviceId", deviceId)
        val json = request("POST", "/api/license/activate", body)
        val tok = json.optString("token")
        if (tok.isBlank()) throw LicenseError("server did not return a token")
        val snap = parseSnap(json.getJSONObject("license"))
        prefs.edit().putString("token", tok).putString("snap", json.getJSONObject("license").toString()).apply()
        return snap
    }

    /** Re-check the stored token; rejects revoked/expired keys. */
    suspend fun verify(): Snap {
        val tok = token ?: throw LicenseError("not activated")
        val json = request("GET", "/api/license/verify", null, tok)
        val snap = parseSnap(json.getJSONObject("license"))
        prefs.edit().putString("snap", json.getJSONObject("license").toString()).apply()
        return snap
    }

    fun logout() {
        prefs.edit().remove("token").remove("snap").apply()
    }

    /** Owner console call (same endpoint the desktop Owner tab uses). */
    suspend fun owner(payload: JSONObject): JSONObject =
        request("POST", "/api/license/owner", payload)

    suspend fun serverReachable(): Boolean = try {
        val json = request("GET", "/api/health", null)
        json.optBoolean("ok", false)
    } catch (_: Exception) {
        false
    }

    private fun parseSnap(o: JSONObject) = Snap(
        plan = o.optString("plan", "?"),
        expiresAt = o.optLong("expiresAt", 0),
        remainingMs = o.optLong("remainingMs", 0),
        status = o.optString("status", "active"),
        owner = o.optBoolean("owner", false),
        devices = o.optInt("devices", 0),
        maxDevices = o.optInt("maxDevices", 0),
    )

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject?,
        bearerToken: String? = token,
    ): JSONObject = withContext(Dispatchers.IO) {
        val url = URL(baseUrl + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("accept", "application/json")
            setRequestProperty("user-agent", "HomescapesTool-Android/${BuildConfig.VERSION_NAME}")
            if (!bearerToken.isNullOrBlank()) setRequestProperty("x-hs-token", bearerToken)
            if (body != null) {
                doOutput = true
                setRequestProperty("content-type", "application/json")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                throw LicenseError("server returned $code with an unreadable body", code)
            }
            if (code !in 200..299 || !json.optBoolean("ok", true)) {
                val msg = json.optString("error")
                throw LicenseError(msg.ifBlank { "request failed ($code)" }, code)
            }
            return@withContext json
        } catch (e: LicenseError) {
            throw e
        } catch (e: Exception) {
            throw LicenseError(
                "Cannot reach the licence server. Check your internet connection " +
                    "(${e.javaClass.simpleName})."
            )
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        /** The same hosted backend the EXE ships against. */
        const val DEFAULT_BASE = "https://am-homesc-v3bt.onrender.com"
    }
}
