package com.homescapestool.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.homescapestool.app.data.LicenseRepository
import com.homescapestool.app.data.OwnerApi
import com.homescapestool.app.data.PlayrixApi
import com.homescapestool.app.device.DeviceInfo
import com.homescapestool.app.device.GameFiles
import com.homescapestool.app.device.RootShell
import com.homescapestool.app.engine.Cards
import com.homescapestool.app.engine.Catalog
import com.homescapestool.app.engine.CloneEngine
import com.homescapestool.app.engine.CodecResult
import com.homescapestool.app.engine.ContainerCodec
import com.homescapestool.app.engine.Cosmetics
import com.homescapestool.app.engine.Field
import com.homescapestool.app.engine.Friends
import com.homescapestool.app.engine.Integrity
import com.homescapestool.app.engine.Op
import com.homescapestool.app.engine.SeasonTicket
import com.homescapestool.app.engine.SaveError
import com.homescapestool.app.engine.SaveGame
import com.homescapestool.app.engine.applyOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    val cards: Cards.AlbumState = Cards.read(save)
    val friends: List<Friends.Friend> = Friends.read(save)
    val season: SeasonTicket.Candidate? = runCatching { SeasonTicket.select(save) }.getOrNull()
    val ownedAvatars: Set<String> = Cosmetics.owned(save, Cosmetics.Kind.AVATARS)
    val ownedFrames: Set<String> = Cosmetics.owned(save, Cosmetics.Kind.FRAMES)
    val ownedStyles: Set<String> = Cosmetics.owned(save, Cosmetics.Kind.STYLES)
    val ownedBadges: Set<String> = Cosmetics.owned(save, Cosmetics.Kind.BADGES)
    val ownedTitles: Set<String> = Cosmetics.owned(save, Cosmetics.Kind.TITLES)

    fun owned(kind: Cosmetics.Kind): Set<String> = when (kind) {
        Cosmetics.Kind.AVATARS -> ownedAvatars
        Cosmetics.Kind.FRAMES -> ownedFrames
        Cosmetics.Kind.STYLES -> ownedStyles
        Cosmetics.Kind.BADGES -> ownedBadges
        Cosmetics.Kind.TITLES -> ownedTitles
    }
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
    val featureResult: String? = null,
    val ownerRows: List<OwnerApi.Row> = emptyList(),
    val ownerBusy: Boolean = false,
    val ownerError: String? = null,
    val ownerIssued: String? = null,
    val sending: Boolean = false,
    val sendDone: Int = 0,
    val sendTotal: Int = 0,
    val sendProgress: String = "",
    val sendReport: List<String> = emptyList(),
) {
    val dirty: Boolean get() = pending.isNotEmpty()
}

class StudioViewModel(app: Application) : AndroidViewModel(app) {

    private val licence = LicenseRepository(app)
    private val ownerApi = OwnerApi(licence)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            if (licence.token != null) {
                _ui.update { it.copy(licenceLoading = true, activated = true, snap = licence.cachedSnap()) }
                try {
                    val snap = licence.verify()
                    _ui.update {
                        it.copy(
                            licenceLoading = false,
                            activated = snap.active,
                            snap = snap,
                            licenceError = if (snap.active) null else statusMessage(snap),
                        )
                    }
                    if (snap.active) refreshDevice()
                } catch (e: Exception) {
                    _ui.update { it.copy(licenceLoading = false, activated = false, licenceError = e.message) }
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
        _ui.update { s -> s.copy(logs = (listOf(LogEntry(time, level, title, detail)) + s.logs).take(300)) }
    }

    /* ------------------------------------------------------------- licence -- */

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
        _ui.update { it.copy(activated = false, snap = null, save = null, pending = emptyMap(), licenceError = null) }
        log(LogEntry.Level.INFO, "Signed out")
    }

    fun setServer(url: String) {
        licence.setBaseUrl(url)
        log(LogEntry.Level.INFO, "Licence server set", licence.baseUrl)
    }

    /* -------------------------------------------------------------- device -- */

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
                    "${loaded.values.size} fields · ${loaded.raw.size / 1024} KB · " +
                        "${loaded.cards.uniqueOwned} cards" +
                        (loaded.season?.let { " · season ${it.season}" } ?: ""),
                )
            } catch (e: Exception) {
                _ui.update { it.copy(saveLoading = false) }
                log(LogEntry.Level.ERR, "Load failed", e.message ?: "unknown error")
            }
        }
    }

    /* --------------------------------------------------------------- edits -- */

    fun stage(path: String, value: Any?) {
        _ui.update { s ->
            if (value == null) s.copy(pending = s.pending - path) else s.copy(pending = s.pending + (path to value))
        }
    }

    fun clearStaged() = _ui.update { it.copy(pending = emptyMap()) }

    fun applyAndPush() {
        val staged = _ui.value.pending
        if (staged.isEmpty()) {
            log(LogEntry.Level.WARN, "Nothing staged", "Change a value first")
            return
        }
        pushWith("Fields updated") { save ->
            val failed = ArrayList<String>()
            for ((path, value) in staged) {
                try {
                    save.setOrCreate(path, value)
                } catch (e: SaveError) {
                    failed.add(path)
                }
            }
            val verified = staged.filter { (p, v) -> v is Number && save.has(p) && save.number(p) == v.toLong() }
            if (verified.size != staged.count { it.value is Number }) {
                throw SaveError("staged value did not read back after write")
            }
            "${staged.size} fields" + if (failed.isEmpty()) "" else " · ${failed.size} refused"
        }
    }

    fun grantCards(nums: List<Int>, copies: Int) {
        if (nums.isEmpty()) {
            log(LogEntry.Level.WARN, "No cards selected", "Pick at least one card")
            return
        }
        pushWith("Cards sent") { save ->
            val plan = Cards.planGrants(save, nums, copies)
            if (plan.ops.isEmpty()) throw SaveError("every selected card is already at the stock cap")
            val errs = save.applyOps(plan.ops)
            if (errs.isNotEmpty()) throw SaveError(errs.first())
            "added ${plan.added.size} · bumped ${plan.bumps.size}" +
                if (plan.capped.isEmpty()) "" else " · ${plan.capped.size} at cap"
        }
    }

    /**
     * Send cards to friends through Playrix's own SaveBox — the same live flow
     * the desktop client uses, so the recipient really receives the card.
     * One (card, friend) pair per round-trip, paced like the desktop UI.
     */
    fun sendCardsToFriends(friendIds: List<String>, nums: List<Int>) {
        if (_ui.value.sending) return
        if (friendIds.isEmpty() || nums.isEmpty()) {
            log(LogEntry.Level.WARN, "Nothing to send", "Pick at least one friend and one card")
            return
        }
        val total = friendIds.size * nums.size
        viewModelScope.launch {
            _ui.update {
                it.copy(sending = true, sendDone = 0, sendTotal = total, sendProgress = "Registering account…", sendReport = emptyList())
            }
            val api = PlayrixApi()
            try {
                val creds = withContext(Dispatchers.IO) { api.register() }
                log(LogEntry.Level.OK, "Playrix account opened", "${creds.name} · level ${creds.level} · ${creds.cityId}")

                var sent = 0
                var failed = 0
                var done = 0
                val report = ArrayList<String>()
                outer@ for (num in nums) {
                    for (friend in friendIds) {
                        val cardId = Cards.cardIdOf(num)
                        val res = withContext(Dispatchers.IO) { api.sendCard(creds, friend, cardId) }
                        done++
                        if (res.ok && res.status == "sent") sent++
                        else {
                            failed++
                            if (report.size < 40) report.add("$cardId → $friend: ${res.error ?: res.status}")
                        }
                        _ui.update {
                            it.copy(
                                sendDone = done,
                                sendProgress = "Sent $sent · failed $failed · $done/$total",
                                sendReport = report.toList(),
                            )
                        }
                        if (done < total) delay(850)
                    }
                }
                _ui.update {
                    it.copy(
                        sending = false,
                        sendProgress = "Done — sent $sent of $total",
                        sendReport = report,
                    )
                }
                log(
                    if (failed == 0) LogEntry.Level.OK else LogEntry.Level.WARN,
                    "Cards sent to friends",
                    "$sent of $total delivered" + if (failed == 0) "" else " · $failed failed",
                )
            } catch (e: Exception) {
                _ui.update { it.copy(sending = false, sendProgress = "Failed", sendReport = listOf(e.message ?: "unknown error")) }
                log(LogEntry.Level.ERR, "Send to friends failed", e.message ?: "unknown error")
            }
        }
    }

    fun maxSeason() {        pushWith("Season maxed") { save ->
            val plan = SeasonTicket.planMax(save)
            val errs = save.applyOps(plan.ops)
            if (errs.isNotEmpty()) throw SaveError(errs.first())
            "${plan.season} · ${plan.points} points" + if (plan.inProgress) "" else " (season not live)"
        }
    }

    fun applyCosmetic(kind: Cosmetics.Kind, id: String, equip: Boolean) {
        pushWith(if (equip) "${kind.label} equipped" else "${kind.label} granted") { save ->
            val ops = ArrayList<Op>(Cosmetics.grant(save, kind, listOf(id)))
            if (equip) ops.addAll(Cosmetics.equip(save, kind, id))
            if (ops.isEmpty()) throw SaveError("$id is already owned and equipped")
            val errs = save.applyOps(ops)
            if (errs.isNotEmpty()) throw SaveError(errs.first())
            id
        }
    }

    fun cloneAccount(includeProgression: Boolean) {
        pushWith(if (includeProgression) "IGG account cloned + progress" else "IGG account cloned") { save ->
            val donorBytes = withContext(Dispatchers.IO) {
                getApplication<Application>().assets.open("IGG-account.db").use { it.readBytes() }
            }
            val donorCodec = ContainerCodec.decode(donorBytes)
            val donor = SaveGame(donorCodec.bytes)
            val plan = CloneEngine.plan(donor, save, includeProgression = includeProgression)
            val errs = save.applyOps(plan.ops)
            val copied = plan.perRoot.count { it.fields > 0 }
            val roots = plan.perRoot.filter { it.fields > 0 }.joinToString(" · ") { "${it.root} ${it.fields}" }
            val prog = if (plan.progression.isEmpty()) "" else
                " · progress " + plan.progression.joinToString { "${it.path.substringAfterLast('.')} ${it.from ?: "—"}→${it.to}" }
            for (n in plan.notes) log(LogEntry.Level.WARN, "Clone note", n)
            _ui.update {
                it.copy(
                    featureResult = buildString {
                        append("$copied/${plan.perRoot.size} roots · ${plan.contentFields} content fields")
                        if (plan.progression.isNotEmpty()) {
                            append("\n")
                            append(plan.progression.joinToString("\n") { p -> "${p.path}: ${p.from ?: "absent"} → ${p.to}" })
                        }
                        append("\n")
                        append(roots)
                    },
                )
            }
            "$copied/${plan.perRoot.size} roots · ${plan.contentFields} fields" +
                if (errs.isEmpty()) "" else " · ${errs.size} skipped" + prog
        }
    }

    /**
     * The one audited pipeline every feature uses: pull fresh bytes, transform,
     * re-derive the mirrors, commit, re-decode the output, push, reload.
     */
    private fun pushWith(label: String, build: suspend (SaveGame) -> String) {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, busyLabel = "Reading save…", featureResult = null) }
            try {
                val out = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    val save = SaveGame(codec.bytes)
                    val detail = build(save)
                    Integrity.refresh(save)
                    val plain = save.commit()
                    val encoded = ContainerCodec.encode(plain, codec)
                    // Never push a container we cannot read back.
                    ContainerCodec.decode(encoded)
                    encoded to detail
                }
                _ui.update { it.copy(busyLabel = "Writing to device…") }
                withContext(Dispatchers.IO) {
                    GameFiles.push(out.first, getApplication<Application>().cacheDir, restart = true) { msg ->
                        _ui.update { s -> s.copy(busyLabel = msg) }
                    }
                }
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = GameFiles.pull()
                    val codec = ContainerCodec.decode(bytes)
                    LoadedSave(bytes, codec, SaveGame(codec.bytes))
                }
                _ui.update { it.copy(busy = false, busyLabel = "", save = loaded, pending = emptyMap()) }
                log(LogEntry.Level.OK, label, out.second)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.ERR, "$label — failed", e.message ?: "unknown error")
            }
        }
    }

    /* ---------------------------------------------------------------- save -- */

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
                    val r = RootShell.run(
                        "cp \"${GameFiles.SAVE}\" \"${GameFiles.TOOL_BACKUP}\" && chmod 600 \"${GameFiles.TOOL_BACKUP}\""
                    )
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

    /**
     * Fresh Start — back the three files up to this app's storage, then remove
     * them so the game creates a new account, and relaunch.
     */
    fun freshStart() {
        if (_ui.value.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, busyLabel = "Saving a backup copy…") }
            try {
                val dir = getApplication<Application>().filesDir
                withContext(Dispatchers.IO) {
                    for (name in listOf("SaveGame.db", "SaveGame.db.bak", "SaveGame.db.buf")) {
                        val src = "/data/data/${GameFiles.PKG}/$name"
                        if (RootShell.run("ls \"$src\"").ok) {
                            val r = RootShell.run("cat \"$src\"", 60_000)
                            if (r.ok) java.io.File(dir, "${name}.freshstart").writeBytes(r.out)
                        }
                    }
                    GameFiles.deleteSaves()
                    GameFiles.start()
                }
                _ui.update { it.copy(busy = false, busyLabel = "", save = null, pending = emptyMap()) }
                log(LogEntry.Level.WARN, "Fresh Start done", "Files copied to this app's storage, then removed")
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, busyLabel = "") }
                log(LogEntry.Level.ERR, "Fresh Start failed", e.message ?: "unknown error")
            }
        }
    }

    fun gameControl(open: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { if (open) GameFiles.start() else GameFiles.forceStop() }
            log(LogEntry.Level.INFO, if (open) "Homescapes launched" else "Homescapes stopped")
            refreshDevice()
        }
    }

    /* --------------------------------------------------------------- owner -- */

    fun ownerRefresh(passcode: String) {
        viewModelScope.launch {
            _ui.update { it.copy(ownerBusy = true, ownerError = null) }
            try {
                val rows = ownerApi.list(passcode)
                _ui.update { it.copy(ownerBusy = false, ownerRows = rows) }
            } catch (e: Exception) {
                _ui.update { it.copy(ownerBusy = false, ownerError = e.message) }
            }
        }
    }

    fun ownerIssue(passcode: String, plan: String, days: Int, devices: Int) {
        viewModelScope.launch {
            _ui.update { it.copy(ownerBusy = true, ownerError = null, ownerIssued = null) }
            try {
                val key = ownerApi.issue(passcode, plan, days, devices)
                _ui.update { it.copy(ownerBusy = false, ownerIssued = key) }
                log(LogEntry.Level.OK, "Key issued", key)
                val rows = ownerApi.list(passcode)
                _ui.update { it.copy(ownerRows = rows) }
            } catch (e: Exception) {
                _ui.update { it.copy(ownerBusy = false, ownerError = e.message) }
            }
        }
    }

    fun ownerSetActive(passcode: String, key: String, active: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(ownerBusy = true, ownerError = null) }
            try {
                ownerApi.setActive(passcode, key, active)
                _ui.update { it.copy(ownerBusy = false, ownerRows = ownerApi.list(passcode)) }
            } catch (e: Exception) {
                _ui.update { it.copy(ownerBusy = false, ownerError = e.message) }
            }
        }
    }

    fun clearFeatureResult() = _ui.update { it.copy(featureResult = null) }

    fun expiryLabel(snap: LicenseRepository.Snap?): String {
        val s = snap ?: return "—"
        if (s.expiresAt == 0L) return "lifetime"
        val days = s.remainingMs / 86_400_000.0
        return if (days >= 1) "${days.toInt()} days left" else "${(s.remainingMs / 3_600_000.0).toInt()} h left"
    }

    fun deviceId(): String = licence.deviceId
    fun serverUrl(): String = licence.baseUrl
}
