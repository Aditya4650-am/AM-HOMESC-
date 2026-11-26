package com.homescapestool.app.device

import com.homescapestool.app.engine.SaveError
import java.io.File

/**
 * Every file operation the desktop client performs over ADB, done locally
 * through `su` — the tool runs on the same device as the game.
 *
 * Push mirrors the shipped EXE exactly:
 *   1. force-stop the game (or it overwrites our write on its next save),
 *   2. snapshot the pre-edit file to `SaveGame.db.hcsbak` (our own backup, so
 *      Restore always undoes the push),
 *   3. `cp` the new bytes over the save and set mode 600. `cp` writes into the
 *      EXISTING inode, so the game's ownership/SELinux context is preserved,
 *   4. relaunch.
 */
object GameFiles {

    const val PKG = "com.playrix.homescapes"
    const val SAVE = "/data/data/$PKG/SaveGame.db"
    const val TOOL_BACKUP = "$SAVE.hcsbak"

    private const val MAX_SAVE = 64L * 1024 * 1024

    fun installed(): Boolean =
        RootShell.run("pm path $PKG").ok

    fun isRunning(): Boolean =
        RootShell.text("pidof $PKG").isNotEmpty()

    fun forceStop(): Boolean = RootShell.run("am force-stop $PKG", 20_000).ok

    fun start(): Boolean {
        val r = RootShell.run(
            "monkey -p $PKG -c android.intent.category.LAUNCHER 1",
            25_000,
        )
        return r.ok
    }

    fun saveExists(): Boolean = RootShell.run("ls \"$SAVE\"").ok

    /** Read `SaveGame.db` off the device. Falls back to the game's own .bak. */
    fun pull(): ByteArray {
        for (path in listOf(SAVE, "$SAVE.bak")) {
            val r = RootShell.run("cat \"$path\"", 60_000)
            if (r.ok && r.out.size >= 16) {
                if (r.out.size > MAX_SAVE) throw SaveError("save is larger than the 64 MB safety limit")
                return r.out
            }
        }
        throw SaveError(
            "Could not read SaveGame.db. Check that this device is rooted and that " +
                "Homescapes has been opened at least once."
        )
    }

    /**
     * Write edited bytes back. Returns the path that was written.
     * [cacheDir] must be this app's cache directory (root can read it).
     */
    fun push(bytes: ByteArray, cacheDir: File, restart: Boolean, log: (String) -> Unit = {}): String {
        if (bytes.size < 16) throw SaveError("save output too short to push")
        if (!saveExists()) throw SaveError("SaveGame.db not found — open Homescapes once first")

        log("Stopping Homescapes…")
        if (!forceStop()) throw SaveError("could not stop Homescapes")
        Thread.sleep(500)

        val staged = File(cacheDir, "push_savegame.db")
        staged.writeBytes(bytes)
        staged.setReadable(true, false)

        log("Backing up the current save…")
        val cmd = "cp \"$SAVE\" \"$TOOL_BACKUP\" 2>/dev/null; " +
            "cp \"${staged.absolutePath}\" \"$SAVE\"; " +
            "chmod 600 \"$SAVE\"; chmod 600 \"$TOOL_BACKUP\" 2>/dev/null"
        val r = RootShell.run(cmd, 60_000)
        if (!r.ok) throw SaveError("write failed: ${r.err.ifBlank { "su exited ${r.code}" }}")

        // Verify by size — a truncated write must never be reported as success.
        val now = RootShell.text("stat -c %s \"$SAVE\"")
        val written = now.toLongOrNull()
        if (written != null && written != bytes.size.toLong()) {
            throw SaveError("write landed $written bytes, expected ${bytes.size} — not relaunching")
        }
        staged.delete()

        if (restart) {
            log("Relaunching Homescapes…")
            start()
        }
        return SAVE
    }

    fun hasBackup(): Boolean = RootShell.run("ls \"$TOOL_BACKUP\"").ok

    /** Put the pre-edit snapshot back. */
    fun restore(): Boolean {
        if (!hasBackup()) throw SaveError("no tool backup on this device yet")
        forceStop()
        Thread.sleep(400)
        val r = RootShell.run(
            "cp \"$TOOL_BACKUP\" \"$SAVE\" && chmod 600 \"$SAVE\"",
            45_000,
        )
        if (!r.ok) throw SaveError("restore failed: ${r.err.ifBlank { "su exited ${r.code}" }}")
        start()
        return true
    }

    /** Delete the three save files — the desktop Fresh Start, verbatim. */
    fun deleteSaves(): Boolean {
        forceStop()
        Thread.sleep(500)
        val r = RootShell.run(
            "rm -f \"$SAVE\" \"$SAVE.bak\" \"$SAVE.buf\"",
            30_000,
        )
        if (!r.ok) throw SaveError("delete failed: ${r.err.ifBlank { "su exited ${r.code}" }}")
        return true
    }
}

data class DeviceInfo(
    val model: String,
    val android: String,
    val rooted: Boolean,
    val gameInstalled: Boolean,
    val gameRunning: Boolean,
) {
    companion object {
        fun read(): DeviceInfo = DeviceInfo(
            model = RootShell.text("getprop ro.product.model").ifBlank { "Unknown device" },
            android = RootShell.text("getprop ro.build.version.release").ifBlank { "?" },
            rooted = RootShell.available(),
            gameInstalled = GameFiles.installed(),
            gameRunning = GameFiles.isRunning(),
        )
    }
}
