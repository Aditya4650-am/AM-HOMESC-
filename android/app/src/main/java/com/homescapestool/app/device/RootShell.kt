package com.homescapestool.app.device

import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Root shell access.
 *
 * The tool runs on the same Android device as the game, so the operations the
 * desktop client performs over ADB are performed here through `su`. Root is
 * never assumed: [available] proves it, and every command reports its exit
 * code and stderr so the UI can tell the operator exactly what failed.
 */
object RootShell {

    class Result(val code: Int, val out: ByteArray, val err: String, val timedOut: Boolean) {
        val ok: Boolean get() = code == 0 && !timedOut
        fun text(): String = String(out, Charsets.UTF_8)
    }

    private const val DEFAULT_TIMEOUT = 60_000L

    @Volatile
    private var cached: Boolean? = null

    /** True when `su` exists and yields uid 0. Result is cached after the first probe. */
    fun available(refresh: Boolean = false): Boolean {
        val c = cached
        if (c != null && !refresh) return c
        val r = run("id", 15_000)
        val yes = r.ok && r.text().contains("uid=0")
        cached = yes
        return yes
    }

    fun run(cmd: String, timeoutMs: Long = DEFAULT_TIMEOUT): Result {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(false)
                .start()

            // Drain both pipes on separate threads: a full pipe would deadlock.
            val stdout = ByteArrayOutputStream()
            var stderr = ""
            val t1 = thread(isDaemon = true) { process.inputStream.use { it.copyTo(stdout) } }
            val t2 = thread(isDaemon = true) {
                stderr = process.errorStream.use { String(it.readBytes(), Charsets.UTF_8) }
            }
            val done = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!done) {
                process.destroyForcibly()
                t1.join(1500)
                t2.join(1500)
                return Result(-1, ByteArray(0), "timed out after ${timeoutMs / 1000}s", true)
            }
            t1.join(3000)
            t2.join(3000)
            Result(process.exitValue(), stdout.toByteArray(), stderr.trim(), false)
        } catch (e: Exception) {
            try { process?.destroyForcibly() } catch (_: Exception) { }
            Result(-1, ByteArray(0), e.message ?: e.javaClass.simpleName, false)
        }
    }

    /** Convenience for commands whose output is text. */
    fun text(cmd: String, timeoutMs: Long = DEFAULT_TIMEOUT): String =
        String(run(cmd, timeoutMs).out, Charsets.UTF_8).trim()
}
