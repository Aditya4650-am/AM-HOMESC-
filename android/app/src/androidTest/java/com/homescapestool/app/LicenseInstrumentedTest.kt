package com.homescapestool.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.homescapestool.app.data.LicenseRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end licence test against a REAL deployment of the same studio backend.
 *
 * Point it at a server with HS_MASTER/HS_OWNER set (see the run instructions in
 * ANDROID.md); it mints nothing itself — the key is supplied by the test env.
 * This exercises the exact production path: activate -> token -> verify.
 */
@RunWith(AndroidJUnit4::class)
class LicenseInstrumentedTest {

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun activatesAndVerifiesWithTheSameToken() = runBlocking {
        val key = InstrumentationRegistry.getArguments().getString("hsKey")
            ?: "HS-V385W-57N0E-4K54Q-Z9HKP"
        val base = InstrumentationRegistry.getArguments().getString("hsBase")
            ?: "http://127.0.0.1:8792"

        val repo = LicenseRepository(ctx)
        repo.setBaseUrl(base)
        repo.logout()

        val snap = repo.activate(key)
        assertEquals("active", snap.status)
        assertTrue("plan should be month", snap.plan == "month")
        assertTrue("devices should be registered", snap.devices >= 1)
        assertNotNull("token must be stored", repo.token)

        // A second call proves the stored token is accepted by the server.
        val verified = repo.verify()
        assertEquals("active", verified.status)
        assertEquals(snap.expiresAt, verified.expiresAt)
    }

    @Test
    fun anUnknownKeyIsRefusedByTheServer() = runBlocking {
        val repo = LicenseRepository(ctx)
        repo.setBaseUrl("http://127.0.0.1:8792")
        repo.logout()
        val failed = try {
            repo.activate("HS-00000-00000-00000-00000")
            false
        } catch (e: Exception) {
            true
        }
        assertTrue("an unknown key must be refused", failed)
    }
}
