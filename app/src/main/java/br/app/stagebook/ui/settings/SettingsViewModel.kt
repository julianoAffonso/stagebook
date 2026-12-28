package br.app.stagebook.ui.settings

import br.app.stagebook.ui.installApk
import br.app.stagebook.data.model.SiteKind
import br.app.stagebook.data.model.SongProfile
import br.app.stagebook.data.model.withProfile
import br.app.stagebook.data.model.ImportSite
import br.app.stagebook.data.model.Instrument
import br.app.stagebook.data.model.ChordListPlace
import br.app.stagebook.data.model.StageFont
import android.content.Context
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.app.stagebook.data.AppUpdater
import br.app.stagebook.data.LibraryRepository
import br.app.stagebook.data.model.Look
import br.app.stagebook.data.model.SectionLang
import br.app.stagebook.data.model.StageColumns
import br.app.stagebook.data.AppLanguage
import br.app.stagebook.data.Languages
import br.app.stagebook.data.MidiFound
import br.app.stagebook.data.MidiPedal
import br.app.stagebook.data.MidiState
import br.app.stagebook.domain.MidiCode
import br.app.stagebook.domain.PedalLearn
import br.app.stagebook.domain.PedalAction
import br.app.stagebook.domain.PedalPress
import br.app.stagebook.ui.isExternal
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import br.app.stagebook.data.device.DeviceTweaks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Immutable
data class PedalKeyUi(val name: String, val action: PedalAction, val device: String = "", val keyCode: Int = 0)

@Immutable
data class SettingsUiState(
    val loading: Boolean = true,
    val look: Look = Look(),
    val songCount: Int = 0,
    val setCount: Int = 0,
    val lastKey: PedalKeyUi? = null,
    val version: String = "",
    val pedalConnected: Boolean = false,
    val reportsOn: Boolean = true,   // a report goes when the app fails (data/ErrorReports), this device's own choice
    val update: UpdateState = UpdateState.Idle,
    val midi: MidiState = MidiState(),
    val language: AppLanguage = AppLanguage.SYSTEM,
    // the history of what was played (user, 22/11): songs played and on how many show days
    val playedSongs: Int = 0,
    val playedDays: Int = 0,
    // completing the library's missing data (user, 22/11): how many songs lack something, and the run going on
    val missingData: Int = 0,
    val triedData: Int = 0,   // songs looked up that still lack what the services don't have
    val enrich: br.app.stagebook.data.LibraryEnricher.Progress = br.app.stagebook.data.LibraryEnricher.Progress(),
)

/** Settings → Update the app. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val versionName: String, val notes: List<br.app.stagebook.data.VersionNotes> = emptyList()) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data object Ready : UpdateState            // downloaded: Android's "Install" tap is still needed
    data object Offline : UpdateState          // couldn't find the published version (no internet?)
    data object DownloadFailed : UpdateState
}

class PendingImport(val json: String, val added: Int, val lyricsChanged: Int)

sealed interface SettingsMessage {
    data class Normalized(val count: Int, val unidentified: Int) : SettingsMessage
    data class Imported(val added: Int, val replaced: Int) : SettingsMessage
    data object ImportFailed : SettingsMessage
    data object ImportNewer : SettingsMessage   // file from a newer Stagebook: update
    data object BackupDone : SettingsMessage
    data object BackupFailed : SettingsMessage
    data class HistoryDone(val lines: Int) : SettingsMessage   // the history spreadsheet was saved, with this many songs
    data object HistoryFailed : SettingsMessage
    data object NotBackup : SettingsMessage
    data object RestoreFailed : SettingsMessage
    data class Restored(val restart: Boolean, val skipped: Int = 0) : SettingsMessage
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: LibraryRepository,
    @ApplicationContext private val context: Context,
    private val updater: AppUpdater,
    private val midi: MidiPedal,
    private val backup: br.app.stagebook.data.Backup,
    private val metronome: br.app.stagebook.data.MetronomeSound,
    private val midiOut: br.app.stagebook.data.MidiOut,
    private val player: br.app.stagebook.player.StagePlayer,
    private val enricher: br.app.stagebook.data.LibraryEnricher,
    private val externalImages: br.app.stagebook.data.ExternalImageStore,
) : ViewModel() {
    /** The external screen's own image: copied to this device; false when the file isn't an image (or is too big). */
    suspend fun saveExternalImage(uri: Uri): Boolean = externalImages.save(uri)
    fun forgetExternalImage() = externalImages.forget()

    private val _midiOutputs = MutableStateFlow<List<br.app.stagebook.data.MidiOutput>>(emptyList())
    /** The MIDI outputs there are right now (read when the list opens). */
    val midiOutputs: StateFlow<List<br.app.stagebook.data.MidiOutput>> = _midiOutputs.asStateFlow()

    fun refreshMidiOutputs() { _midiOutputs.value = midiOut.outputs() }

    /** null = no MIDI output. */
    fun setMidiOut(o: br.app.stagebook.data.MidiOutput?) = repository.updateLook { it.copy(midiOut = o?.key.orEmpty(), midiOutName = o?.name.orEmpty()) }

    val clickApart = metronome.keepsApart

    // the Settings test click: the stage's own path (ClickPath), no count-in
    private var testWait: kotlinx.coroutines.Job? = null
    private val clickTest = br.app.stagebook.domain.MetronomeTest(
        start = { bpm ->
            val look = repository.library.value.look
            val usb = br.app.stagebook.domain.MetronomeOut(look.metroUsbOut, look.metroUsbPair)
            val vol = look.metroVolume
            val way = br.app.stagebook.domain.ClickPath.choose(
                look.playerMode, usb,
                usbNow = { br.app.stagebook.player.StagePlayer.usbClick(bpm, usb, 0, vol) },
                wake = { br.app.stagebook.player.StagePlayer.clickWhenReady(bpm, usb, 0, vol) },
                connect = { player.connectForClick() },
            )
            when (way) {
                br.app.stagebook.domain.ClickPath.Way.USB, br.app.stagebook.domain.ClickPath.Way.WAKE -> metronome.stop()
                // the player turns on for the test: it sounds on the interface once it's ready, on the device if it never is
                br.app.stagebook.domain.ClickPath.Way.CONNECT -> {
                    metronome.stop(); br.app.stagebook.player.StagePlayer.usbClickOff()
                    testWait = viewModelScope.launch {
                        val ready = kotlinx.coroutines.withTimeoutOrNull(TEST_USB_WAIT_MS) { player.usbReady.first { it } } != null
                        if (ready && br.app.stagebook.player.StagePlayer.usbClick(bpm, usb, 0, vol)) metronome.stop()
                        else { br.app.stagebook.player.StagePlayer.usbClickOff(); metronome.start(bpm, 0, vol) }
                    }
                }
                br.app.stagebook.domain.ClickPath.Way.DEVICE -> { br.app.stagebook.player.StagePlayer.usbClickOff(); metronome.start(bpm, 0, vol) }
            }
        },
        stop = { testWait?.cancel(); metronome.stop(); br.app.stagebook.player.StagePlayer.usbClickOff() },
    )
    val clickTesting: StateFlow<Boolean> = clickTest.playing

    /** Metronome settings open with a new interface plugged in: read its outputs there (user, 10/11). */
    fun readInterface() = player.prepareUnread()
    fun toggleClickTest() = clickTest.toggle()
    fun stopClickTest() = clickTest.stop()

    /** Backup read and waiting for the choice of parts to restore. */
    data class PendingRestore(val uri: Uri, val contents: br.app.stagebook.data.Backup.Contents)

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    /** Looks up what the whole library lacks, at each service's pace; [stopEnrich] stops it. */
    fun enrich() = enricher.start()
    fun enrichAgain() = enricher.start(again = true)
    fun stopEnrich() = enricher.stop()

    /** What was played, for the report: read from the library only while the report is on screen. */
    val history: StateFlow<List<br.app.stagebook.data.model.PlayEntry>> = repository.library.map { it.history }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The history of [period] as a spreadsheet at [uri], as [view] shows it, with the column names in the app's language (user, 22/11). */
    fun historyTo(uri: Uri, period: br.app.stagebook.domain.PlayHistory.Period, view: br.app.stagebook.domain.PlayHistory.View, columns: br.app.stagebook.domain.PlayHistory.Columns, separator: Char) = viewModelScope.launch {
        val (csv, rows) = br.app.stagebook.domain.PlayHistory.sheet(repository.library.value.history, period, view, java.time.LocalDate.now(), columns, separator)
        val ok = runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(csv.toByteArray()) } } }.isSuccess
        _messages.send(if (ok) SettingsMessage.HistoryDone(rows) else SettingsMessage.HistoryFailed)
    }

    // the files are opened off the screen's thread: where they live (Drive, a USB stick) can take seconds to answer
    fun backupTo(uri: Uri, parts: Set<br.app.stagebook.data.Backup.Part>) = viewModelScope.launch {
        val ok = runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { backup.write(it, parts) } } }.isSuccess
        _messages.send(if (ok) SettingsMessage.BackupDone else SettingsMessage.BackupFailed)
    }

    /** Open file: a .stagebook shows the parts to choose; an old songs file (.json) adds the songs. */
    fun inspectBackup(uri: Uri) = viewModelScope.launch {
        // a file tapped outside the app while the window of the one before is still open: the cache keeps one received
        // file, so that window would restore from a copy that is gone. The new file takes its place, whatever it is
        _pendingRestore.value = null
        val c =runCatching { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { backup.inspect(it) } } }.getOrNull()
        when {
            c == null -> importFrom(uri)   // not a .stagebook: tries the old songs file (or says it couldn't)
            c.newer -> _messages.send(SettingsMessage.ImportNewer)
            else -> _pendingRestore.value = PendingRestore(uri, c)
        }
    }

    fun cancelRestore() { _pendingRestore.value = null }

    /** The file just restored brought a band saved by another device: said in a window that outlives the screen. */
    private val _bandAgain = MutableStateFlow(false)
    val bandAgain: StateFlow<Boolean> = _bandAgain.asStateFlow()
    fun bandAgainSeen() { _bandAgain.value = false }

    /** Erase everything: Android clears the app data (songs, tracks, settings, band) and closes it; it opens clean. */
    fun factoryReset() { context.getSystemService(android.app.ActivityManager::class.java)?.clearApplicationUserData() }

    fun restore(parts: Set<br.app.stagebook.data.Backup.Part>, replace: Boolean) = viewModelScope.launch {
        val p = _pendingRestore.value ?: return@launch
        _pendingRestore.value = null
        val ok = runCatching { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(p.uri)!!.use { backup.restore(it, parts, replace) } } }.getOrDefault(false)
        if (ok && backup.bandAgain) _bandAgain.value = true
        // settings restored (language, look): the screen opens again so they apply
        _messages.send(if (!ok) SettingsMessage.RestoreFailed else SettingsMessage.Restored(br.app.stagebook.data.Backup.Part.SETTINGS in parts, backup.skipped))
    }

    private val lastKey = MutableStateFlow<PedalKeyUi?>(null)
    private val learn = PedalLearn()
    // the language shown in the picker: kept here, not read once, because changing the language recreates the
    // Activity and this ViewModel survives it (a value read at creation stayed stale: bug found on the TCL, 31/10)
    private val language = MutableStateFlow(Languages.get(context))
    // input devices connected now (the pedal shows here when connected)
    private val inputManager = context.getSystemService(InputManager::class.java)
    private val devices = MutableStateFlow(connectedDevices())
    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) { devices.value = connectedDevices() }
        override fun onInputDeviceRemoved(id: Int) { devices.value = connectedDevices() }
        override fun onInputDeviceChanged(id: Int) { devices.value = connectedDevices() }
    }

    init {
        inputManager?.registerInputDeviceListener(deviceListener, null)
        // leftover from an earlier update (already installed or abandoned)
        viewModelScope.launch(Dispatchers.IO) { updater.clean() }
    }

    override fun onCleared() {
        clickTest.stop()
        inputManager?.unregisterInputDeviceListener(deviceListener)
        midi.stopScan()
    }

    private fun connectedDevices(): Set<String> =
        InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it)?.takeIf(::isExternal)?.name }.toSet()
    private val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

    private val update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private var updateJob: Job? = null
    private var downloaded: File? = null
    // APK downloaded and checked: the screen opens the Android installer
    private val _install = Channel<Unit>(Channel.CONFLATED)
    val install = _install.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(repository.loaded, repository.library, lastKey, devices, update) { loaded, lib, key, connected, up ->
            // the command comes from the current choice: changing the picker updates what the card shows right away
            val shown = key?.copy(action = PedalAction.of(key.keyCode, lib.look.pedalKeys))
            SettingsUiState(!loaded, lib.look, lib.songs.size, lib.sets.size, lastKey = shown, version = version, pedalConnected = lib.look.pedalName in connected, update = up)
                .let { st -> br.app.stagebook.domain.PlayHistory.summary(lib.history).let { (n, d) -> st.copy(playedSongs = n, playedDays = d) } }
                .let { st -> enricher.counts(lib.songs).let { (missing, tried) -> st.copy(missingData = missing, triedData = tried) } }
        }.flowOn(kotlinx.coroutines.Dispatchers.Default),   // every song's text is read for the counts: not on the screen's thread (audit 22/11)
        midi.state,
        language,
        enricher.progress,
        br.app.stagebook.data.ErrorReports.on,
    ) { s, m, lang, e, reports -> s.copy(midi = m, language = lang, enrich = e, reportsOn = reports) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Saves the language and updates the picker at once; the screen then recreates to apply it. */
    fun setLanguage(lang: AppLanguage) {
        Languages.set(context, lang)
        language.value = lang
    }

    private val _messages = Channel<SettingsMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun setFont(sp: Float) = repository.updateLook { it.copy(fontSp = sp.coerceIn(Look.MIN_FONT, Look.MAX_FONT)) }
    fun setTextColor(argb: Int) = repository.updateLook { it.copy(fg = argb) }
    fun setBackground(argb: Int) = repository.updateLook { it.copy(bg = argb) }
    fun setBold(on: Boolean) = repository.updateLook { it.copy(bold = on) }
    fun setSectionColor(argb: Int) = repository.updateLook { it.copy(sectionColor = argb) }
    fun setShowSections(on: Boolean) = repository.updateLook { it.copy(showSections = on) }
    /** The menu's handle moved on a Settings page: the same place as on the stage. */
    fun setDrawerHandle(y: Float, right: Boolean) = repository.updateLook { it.copy(drawerHandleY = y.coerceIn(br.app.stagebook.ui.stage.HANDLE_MIN, br.app.stagebook.ui.stage.HANDLE_MAX), drawerHandleRight = right) }
    fun setPdfInvert(on: Boolean) = repository.updateLook { it.copy(pdfInvert = on) }

    fun setTranslateSections(on: Boolean) = repository.updateLook { it.copy(translateSections = on) }
    fun setFontFamily(f: StageFont) = repository.updateLook { it.copy(font = f) }
    fun setChordFont(f: StageFont) = repository.updateLook { it.copy(chordFont = f) }
    fun setSectionFont(f: StageFont) = repository.updateLook { it.copy(sectionFont = f) }
    fun setInstrument(i: Instrument) = repository.updateLook { it.copy(instrument = i) }
    fun setSites(kind: SiteKind, sites: List<ImportSite>) =
        repository.updateLook {
            when (kind) {
                SiteKind.CHORDS -> it.copy(chordSites = sites)
                SiteKind.PDF -> it.copy(pdfSites = sites)
                SiteKind.LYRICS -> it.copy(lyricSites = sites)
            }
        }

    fun setPlayerMode(on: Boolean) {
        repository.updateLook { it.copy(playerMode = on).copy(essentialAlertOff = false) }
        if (!on) br.app.stagebook.player.StagePlayer.turnOff()   // when off, nothing from the player keeps running
        else viewModelScope.launch(Dispatchers.IO) { DeviceTweaks.ensure(context) }   // the player's tweaks were left alone while it was off
    }
    fun setBandOn(on: Boolean) = repository.updateLook { it.copy(bandOn = on).copy(essentialAlertOff = false) }
    fun setInternetOn(on: Boolean) = repository.updateLook { it.copy(internetOn = on).copy(essentialAlertOff = false) }
    fun setExtrasOn(on: Boolean) = repository.updateLook { it.copy(extrasOn = on).copy(essentialAlertOff = false) }
    fun setReportsOn(on: Boolean) = br.app.stagebook.data.ErrorReports.turn(context, on)

    // touching any part clears "Don't show again": the alert on open comes back with the new list
    /**
     * Turning on turns off all four (player included); turning off brings back band, internet and extras (the player
     * stays as it was: it starts off).
     */
    fun setEssential(on: Boolean) {
        repository.updateLook {
            // turning it off brings every part back, the player too (user, 31/10: it stayed off)
            it.copy(bandOn = !on, internetOn = !on, extrasOn = !on, playerMode = !on)
                .copy(essentialAlertOff = false, webEditorOn = if (on) false else it.webEditorOn)
        }
        if (on) br.app.stagebook.player.StagePlayer.turnOff()
        else viewModelScope.launch(Dispatchers.IO) { DeviceTweaks.ensure(context) }   // the player is back: so are its tweaks
    }
    fun setChordTap(on: Boolean) = repository.updateLook { it.copy(chordTap = on) }
    fun setWebEditorOn(on: Boolean) = repository.updateLook { it.copy(webEditorOn = on) }
    fun setChordList(p: ChordListPlace) = repository.updateLook { it.copy(chordList = p) }
    fun setProfile(profile: SongProfile) = repository.updateLook { it.withProfile(profile) }
    fun setSectionScale(s: Float) = repository.updateLook { it.copy(sectionScale = s.coerceIn(Look.MIN_SECTION_SCALE, Look.MAX_SECTION_SCALE)) }
    fun setChordScale(s: Float) = repository.updateLook { it.copy(chordScale = s.coerceIn(Look.MIN_CHORD_SCALE, Look.MAX_CHORD_SCALE)) }
    fun setChordColor(argb: Int) = repository.updateLook { it.copy(chordColor = argb) }
    fun setHighlightColor(argb: Int) = repository.updateLook { it.copy(highlightColor = argb) }
    fun setColumns(c: StageColumns) = repository.updateLook { it.copy(columns = c) }
    fun setMetronome(count: Boolean, sound: Boolean, glow: Boolean, glowColor: Int) =
        repository.updateLook { it.copy(metroCount = count, metroSound = sound, metroGlow = glow, metroGlowColor = glowColor) }
    fun setMetronomeShown(on: Boolean) = repository.updateLook { it.copy(metroShown = on) }
    fun setMetronomeVolume(v: Int) = repository.updateLook { it.copy(metroVolume = v.coerceIn(0, br.app.stagebook.domain.MetronomeClick.FULL_VOLUME)) }
    private val _usb = MutableStateFlow(br.app.stagebook.player.UsbOutputUi())
    /** The plugged USB interface: its way on this device and whether it charges the device (read by [refreshUsb]). */
    val usb: StateFlow<br.app.stagebook.player.UsbOutputUi> = _usb.asStateFlow()

    /** Reads the plugged interface again (Settings shows the player's card, the battery or the USB changed). */
    fun refreshUsb() {
        viewModelScope.launch(Dispatchers.IO) {
            _usb.value = br.app.stagebook.player.UsbRoutes.read(context, repository.library.value.look.usbViaAndroid)
        }
    }

    // With an interface plugged in, the switch is that interface's way on this device, saved as the person's choice
    // (it wins over the app's own switch); with none, it's the default for interfaces with nothing saved. The player
    // connects again the new way, and writes Android's USB routing for it (one writer, only while the player runs).
    fun setUsbViaAndroid(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val plugged = br.app.stagebook.player.UsbRoutes.plugged(context)
            if (plugged != null) {
                br.app.stagebook.player.UsbRoutes.choose(context, plugged, on)
                br.app.stagebook.player.StagePlayer.routeChanged()
            } else {
                repository.updateLook { it.copy(usbViaAndroid = on) }
            }
            _usb.value = br.app.stagebook.player.UsbRoutes.read(context, if (plugged == null) on else repository.library.value.look.usbViaAndroid)
        }
    }

    fun probeClickRoute() {
        if (_usb.value.androidOr(repository.library.value.look.usbViaAndroid)) viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { metronome.probeApart() }
    }
    fun setMetronomeOut(o: br.app.stagebook.domain.MetronomeOut) = repository.updateLook { it.copy(metroUsbOut = o.out, metroUsbPair = o.pair) }
    fun autoTags(national: String, international: String, language: String, preview: Boolean) = repository.autoTags(national, international, language, preview)
    fun setAnnounce(on: Boolean) = repository.updateLook { it.copy(announce = on) }
    fun setExternalShow(show: br.app.stagebook.data.model.ExternalShow) = repository.updateLook { it.copy(externalShow = show) }
    fun setExternalIdle(idle: br.app.stagebook.data.model.ExternalIdle) = repository.updateLook { it.copy(externalIdle = idle) }
    fun setChordPlay(m: br.app.stagebook.data.model.ChordPlayMode) = repository.updateLook { it.copy(chordPlay = m) }
    fun setAutoScroll(level: Int) = repository.updateLook { it.copy(autoScroll = level.coerceIn(1, Look.MAX_AUTO_SCROLL)) }
    fun setStageMode(m: br.app.stagebook.data.model.StageMode) = repository.updateLook { it.copy(stageMode = m) }
    fun setKeepScreenOn(on: Boolean) = repository.updateLook { it.copy(keepScreenOn = on) }
    fun setStageDnd(on: Boolean) = repository.updateLook { it.copy(stageDnd = on) }
    fun setTrackStops(on: Boolean) = repository.updateLook { it.copy(trackStops = on) }
    fun setStopFade(ms: Int) = repository.updateLook { it.copy(stopFadeMs = ms) }
    fun setTrimSilence(on: Boolean) = repository.updateLook { it.copy(trimSilence = on) }

    fun checkUpdate() {
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch {
            update.value = UpdateState.Checking
            val p = updater.published(maxAgeMs = 0)   // the user asked: read now
            update.value = when {
                p == null -> UpdateState.Offline
                p.versionCode > updater.installedCode -> UpdateState.Available(p.versionName, p.notesSince(updater.installedCode))
                else -> UpdateState.UpToDate
            }
        }
    }

    fun downloadUpdate() {
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch {
            update.value = UpdateState.Downloading(0)
            update.value = try {
                downloaded = updater.download { update.value = UpdateState.Downloading(it) }
                _install.trySend(Unit)
                UpdateState.Ready
            } catch (e: IOException) {
                Log.w("stagebook", "update download failed", e)
                UpdateState.DownloadFailed
            }
        }
    }

    /** Installs the downloaded APK (session on Android 12+, the system screen otherwise); nothing if not downloaded yet. */
    fun install(context: android.content.Context): Job = viewModelScope.launch {
        // installed from Settings → About: the app opens there again after the update (user, 09/11)
        context.installApk(updater, downloaded, br.app.stagebook.domain.ResumePoint.SETTINGS + SettingsSection.ABOUT.name)
    }

    /** The downloaded APK that passed the checks, or null. */
    val downloadedApk: java.io.File? get() = downloaded

    fun normalizeSections() {
        viewModelScope.launch {
            val r = repository.normalizeSections(SectionLang.PT)
            _messages.send(SettingsMessage.Normalized(r.changed, r.unidentified))
        }
    }

    /**
     * Pedal test: shows the button received, what it does on stage and which device it came from (and saves the name).
     */
    fun onKey(p: PedalPress) {
        val code = learn.code(p, System.currentTimeMillis()) ?: return
        lastKey.value = PedalKeyUi(p.name, PedalAction.NONE, p.device, code)
        // remembered, so the list shows every button of the pedal with what it does, also the ones left as they come
        if (code !in repository.library.value.look.pedalSeen) repository.updateLook { it.copy(pedalSeen = it.pedalSeen + code) }
        // the saved name is the keyboard pedal's ("connected" comes from the keyboard list); MIDI has its own card
        if (!MidiCode.isMidi(p.code) && p.device.isNotEmpty() && p.device != repository.library.value.look.pedalName) {
            repository.updateLook { it.copy(pedalName = p.device) }
        }
    }

    /** Sets the last button pressed to a stage command. */
    fun setPedalAction(keyCode: Int, action: PedalAction) =
        repository.updateLook { it.copy(pedalKeys = PedalAction.assign(it.pedalKeys, keyCode, action)) }

    /**
     * Takes a button off the list (a pedal that isn't used any more, a key pressed by mistake): its command goes back
     * to the default too. Pressing it again lists it again.
     */
    fun forgetPedalKey(keyCode: Int) {
        repository.updateLook { it.copy(pedalSeen = it.pedalSeen - keyCode, pedalKeys = it.pedalKeys - keyCode) }
        if (lastKey.value?.keyCode == keyCode) lastKey.value = null
    }

    fun resetPedalKeys() = repository.updateLook { it.copy(pedalKeys = emptyMap()) }

    fun midiPermissions() = midi.permissions()
    fun hasMidiPermissions() = midi.hasPermissions()
    fun scanMidi() = midi.scan()
    fun chooseMidi(found: MidiFound) = midi.choose(found)
    fun forgetMidi() = midi.forget()
    fun setMidiUsb(on: Boolean) = repository.updateLook { it.copy(midiUsb = on) }

    /** Import waiting for ok: it would replace the lyrics of songs that already exist. */
    private val _pendingImport = MutableStateFlow<PendingImport?>(null)
    val pendingImport: StateFlow<PendingImport?> = _pendingImport.asStateFlow()

    fun importFrom(uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            }
            json to withContext(Dispatchers.Default) { repository.previewImport(json) }
        }
        val preview = result.getOrNull()
        when {
            result.exceptionOrNull() is br.app.stagebook.data.LibraryCodec.NewerFileException -> _messages.send(SettingsMessage.ImportNewer)
            preview == null -> _messages.send(SettingsMessage.ImportFailed)
            // an old file would replace lyrics edited after it: ask first
            preview.second.lyricsChanged > 0 -> _pendingImport.value = PendingImport(preview.first, preview.second.added, preview.second.lyricsChanged)
            else -> apply(preview.first)
        }
    }

    fun confirmImport() {
        val p = _pendingImport.value ?: return
        _pendingImport.value = null
        viewModelScope.launch { apply(p.json) }
    }

    fun cancelImport() { _pendingImport.value = null }

    private suspend fun apply(json: String) {
        // reading and merging ~200 songs is heavy on the Fire: off the main thread
        val msg = runCatching { withContext(Dispatchers.Default) { repository.importSongs(json) }.let { SettingsMessage.Imported(it.added, it.replaced) } }
            .getOrElse { SettingsMessage.ImportFailed }
        _messages.send(msg)
    }
}

private const val TEST_USB_WAIT_MS = 6_000L   // the interface not ready by then: the test sounds on the device
