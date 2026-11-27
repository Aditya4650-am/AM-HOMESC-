package com.homescapestool.app.data

import org.json.JSONObject

/**
 * Owner console — issue, list and revoke keys through the same backend the
 * desktop Owner tab uses (`POST /api/license/owner`).
 *
 * The passcode is the operator's own `HS_OWNER` secret. It is typed on the
 * device, sent over HTTPS, and never stored by this app.
 */
class OwnerApi(private val licence: LicenseRepository) {

    data class Row(
        val fp: String,
        val plan: String,
        val createdAt: Long,
        val expiresAt: Long,
        val maxDevices: Int,
        val devices: Int,
        val active: Boolean,
        val note: String,
    ) {
        val shortFp: String get() = fp.take(10)
    }

    suspend fun list(passcode: String): List<Row> {
        val json = licence.owner(JSONObject().put("passcode", passcode).put("action", "list"))
        val rows = json.optJSONArray("rows") ?: return emptyList()
        val out = ArrayList<Row>(rows.length())
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            val snap = r.optJSONObject("snap")
            val devices = r.optJSONArray("devices")?.length() ?: 0
            out.add(
                Row(
                    fp = r.optString("fp"),
                    plan = snap?.optString("plan") ?: r.optString("plan"),
                    createdAt = r.optLong("createdAt"),
                    expiresAt = r.optLong("expiresAt"),
                    maxDevices = r.optInt("maxDevices"),
                    devices = devices,
                    active = r.optBoolean("active"),
                    note = r.optString("note"),
                )
            )
        }
        return out
    }

    /** Returns the freshly minted key. */
    suspend fun issue(passcode: String, plan: String, days: Int, devices: Int): String {
        val body = JSONObject()
            .put("passcode", passcode)
            .put("action", "issue")
            .put("plan", plan)
            .put("devices", devices)
        if (days > 0) body.put("days", days)
        val json = licence.owner(body)
        val issued = json.optJSONArray("issued")
        val first = issued?.optJSONObject(0) ?: throw LicenseRepository.LicenseError("server returned no key")
        return first.optString("key")
    }

    suspend fun setActive(passcode: String, key: String, active: Boolean) {
        licence.owner(
            JSONObject()
                .put("passcode", passcode)
                .put("action", if (active) "restore" else "revoke")
                .put("key", key)
        )
    }
}
