package com.homescapestool.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.homescapestool.app.data.LicenseRepository
import com.homescapestool.app.device.DeviceInfo
import com.homescapestool.app.device.GameFiles
import com.homescapestool.app.device.RootShell
import com.homescapestool.app.engine.Catalog
import com.homescapestool.app.engine.CodecResult
import com.homescapestool.app.engine.ContainerCodec
import com.homescapestool.app.engine.Field
import com.homescapestool.app.engine.Integrity
import com.homescapestool.app.engine.SaveError
import com.homescapestool.app.engine.SaveGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LogEntry(
    val time: String,
    val level: Level,
    val title: String,
    val detail: String,
) {
    enum class Level { OK, WARN, ERR, INFO }
}

/** One decoded save plus everything the UI reads from it. */
class LoadedSave(
    val raw: ByteArray,
    val codec: CodecResult,
    val save: SaveGame,
) {
    val values: Map<String, Any> = buildMap {
        for (f in Catalog.all) {
            if (!save.has(f.path)) continue
            put(f.path, if (f.control == Field.Control.TEXT) save.string(f.path) else save.number(f.path))
        }
    }
    val integrity: Integrity.Report = Integrity.read(save)
    val playerName: String = if (save.has("Properties.name")) save.string("Properties.name") else ""
}

data class UiState(
    val licenceReady: Boolean = false,
    val activated: Boolean = false,
    val licenceLoading: Boolean = false,
    val licenceError: String? = null,
    val snap: LicenseRepository.Snap? = null,
    val online: Boolean? = null,
    val device: DeviceInfo? = null,
    val deviceLoading: Boolean = false,
    val save: LoadedSave? = null,
    val saveLoading: Boolean = false,
    val pending: Map<String, Any> = emptyMap(),
    val busy: Boolean = false,
    val busyLabel: String = "",
    val logs: List<LogEntry> = emptyList(),
) {
    val dirty: Boolean get() = pending.isNotEmpty()
}

class StudioViewModel(app: Application) : AndroidViewModel(app) {

    private val licence = LicenseRepository(app)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            // Auto-resume exactly like the EXE: a stored token is re-verified
            // against the server, so revoked or expired keys do not stay in.
            if (licence.token != null) {
                _ui.update { it.copy(licenceLoading = true, activated = true, snap = licence.cachedSnap()) }
                try {
                    val snap = licence.verify()
                    _ui.update { it.copy(licenceLoading = false, activated = snap.active, snap = snap, licenceError = if (snap.active) null else statusMessage(snap)) }
                    if (snap.active) refreshDevice()
                } catch (e: Exception) {
                    _ui.update {
                        it.copy(
                            licenceLoading = false,
                            activated = false,
                            licenceError = e.message,
                        )
                    }
                }
            } else {
                _ui.update { it.copy(licenceReady = true) }
            }
            val reachable = licence.serverReachable()
            _ui.update { it.copy(licenceReady = true, online = reachable) }
        }
    }

    private fun statusMessage(snap: LicenseRepository.Snap): String = when (snap.status) {
        "expired" -> "This key has expired."
        "revoked" -> "This key was revoked."
        else -> "This key is not active."
    }

    fun log(level: LogEntry.Level, title: String, detail: String = "") {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _ui.update { state ->
            state.copy(logs = (listOf(LogEntry(time, level, title, detail)) + state.logs).take(300))
        }
    }

    fun activate(key: String) {
        if (key.isBlank()) {
            _ui.update { it.copy(licenceError = "Enter your key first.") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(licenceLoading = true, licenceError = null) }
            try {
                val snap = licence.activate(key)
                _ui.update { it.copy(licenceLoading = false, activated = true, snap = snap, licenceError = null) }
                log(LogEntry.Level.OK, "Activated", "${snap.plan} · ${expiryLabel(snap)}")
                refreshDevice()
            } catch (e: Exception) {
                val msg = e.message ?: "Activation failed"
                _ui.update { it.copy(licenceLoading = false, activated = false, licenceError = msg) }
                log(LogEntry.Level.ERR, "Activation failed", msg)
            }
        }
    }

    fun logout() {
        licence.logout()
        _ui.update {
            it.copy(activated = false, snap = null, save = null, pending = emptyMap(), licenceError = null)
        }
        log(LogEntry.Level.INFO, "Signed out")
    }

    fun setServer(url: String) {
        licence.setBaseUrl(url)
        log(LogEntry.Level.INFO, "Licence server set", licence.baseUrl)
    }

    fun refreshDevice() {
        if (_ui.value.deviceLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(deviceLoading = true) }
            val info = withContext(Dispatchers.IO) { DeviceInfo.read() }
            _ui.update { it.copy(deviceLoading = false, device = info) }
            if (!info.rooted) log(LogEntry.Level.WARN, "Root not granted", "su did not return uid 0")
            if (!info.gameInstalled) log(LogEntry.Level.WARN, "Homescapes not found", GameFiles.PKG)
        }
    }

    fun loadFromDevice() {
        if (_ui.value.saveLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(saveLoading = true) }
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    LoadedSave(bytes, codec, SaveGame(codec.bytes))
                }
                _ui.update { it.copy(saveLoading = false, save = loaded, pending = emptyMap()) }
                log(
                    LogEntry.Level.OK, "Save loaded",
                    "${loaded.values.size} catalog fields · ${loaded.raw.size / 1024} KB" +
                        (loaded.codec.warning?.let { " · $it" } ?: ""),
                )
            } catch (e: Exception) {
                _ui.update { it.copy(saveLoading = false) }
                log(LogEntry.Level.ERR, "Load failed", e.message ?: "unknown error")
            }
        }
    }

    /** Stage one field change. Null removes the staged value. */
    fun stage(path: String, value: Any?) {
        _ui.update { state ->
            if (value == null) state.copy(pending = state.pending - path)
            else state.copy(pending = state.pending + (path to value))
        }
    }

    fun clearStaged() = _ui.update { it.copy(pending = emptyMap()) }

    /**
     * Apply every staged edit, re-derive the integrity mirrors, then push.
     * The pull happens first so a stale in-memory copy can never clobber a
     * save the game wrote since.
     */
    fun applyAndPush() {
        val staged = _ui.value.pending
        if (staged.isEmpty()) {
            log(LogEntry.Level.WARN, "Nothing staged", "Change a value first")
            return
        }
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, busyLabel = "Reading save…") }
            try {
                val result = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    val save = SaveGame(codec.bytes)
                    val notFound = ArrayList<String>()
                    for ((path, value) in staged) {
                        try {
                            save.setOrCreate(path, value)
                        } catch (e: SaveError) {
                            if (!save.has(path) && value != null) notFound.add(path)
                        }
                    }
                    val mirrors = Integrity.refresh(save)
                    val plain = save.commit()
                    val out = ContainerCodec.encode(plain, codec)
                    // Re-decode the output before touching the device: never
                    // push a container the game could not read back.
                    val check = ContainerCodec.decode(out)
                    val verify = SaveGame(check.bytes)
                    for ((path, value) in staged) {
                        if (value is Number && verify.has(path) && verify.number(path) != value.toLong()) {
                            throw SaveError("post-write check failed for $path")
                        }
                    }
                    Triple(out, verify, mirrors)
                }
                _ui.update { it.copy(busyLabel = "Writing to device…") }
                withContext(Dispatchers.IO) {
                    GameFiles.push(result.first, getApplication<Application>().cacheDir, restart = true) { msg ->
                        _ui.update { it.copy(busyLabel = msg) }
                    }
                }
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    LoadedSave(bytes, codec, SaveGame(codec.bytes))
                }
                _ui.update { it.copy(busy = false, busyLabel = "", save = loaded, pending = emptyMap()) }
                log(
                    LogEntry.Level.OK, "Pushed and verified",
                    "${staged.size} fields · mirrors ${if (result.third.isEmpty()) "unchanged" else result.third.joinToString()}",
                )
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.ERR, "Push failed", e.message ?: "unknown error")
            }
        }
    }

    fun restoreBackup() {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, busyLabel = "Restoring backup…") }
            try {
                withContext(Dispatchers.IO) { GameFiles.restore() }
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    LoadedSave(bytes, codec, SaveGame(codec.bytes))
                }
                _ui.update { it.copy(busy = false, busyLabel = "", save = loaded, pending = emptyMap()) }
                log(LogEntry.Level.OK, "Backup restored", "Relaunched Homescapes")
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.ERR, "Restore failed", e.message ?: "unknown error")
            }
        }
    }

    fun backupNow() {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, busyLabel = "Backing up…") }
            try {
                withContext(Dispatchers.IO) {
                    val r = RootShell.run("cp \"${GameFiles.SAVE}\" \"${GameFiles.TOOL_BACKUP}\" && chmod 600 \"${GameFiles.TOOL_BACKUP}\"")
                    if (!r.ok) throw SaveError(r.err.ifBlank { "su exited ${r.code}" })
                }
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.OK, "Backup created", GameFiles.TOOL_BACKUP)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.ERR, "Backup failed", e.message ?: "unknown error")
            }
        }
    }

    fun gameControl(open: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (open) GameFiles.start() else GameFiles.forceStop()
            }
            log(LogEntry.Level.INFO, if (open) "Homescapes launched" else "Homescapes stopped")
            refreshDevice()
        }
    }

    fun expiryLabel(snap: LicenseRepository.Snap?): String {
        val s = snap ?: return "—"
        if (s.expiresAt == 0L) return "lifetime"
        val days = (s.remainingMs / 86_400_000.0)
        return when {
            days >= 1 -> "${days.toInt()} days left"
            else -> "${(s.remainingMs / 3_600_000.0).toInt()} h left"
        }
    }

    fun deviceId(): String = licence.deviceId
    fun serverUrl(): String = licence.baseUrl
}
