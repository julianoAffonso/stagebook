package br.app.stagebook.ui.settings

import br.app.stagebook.data.model.SiteKind
import br.app.stagebook.data.model.SongProfile
import br.app.stagebook.data.model.profile
import br.app.stagebook.data.model.siteKind
import br.app.stagebook.data.model.sites
import br.app.stagebook.data.model.essential
import androidx.core.net.toUri
import br.app.stagebook.data.AppLinks
import androidx.compose.runtime.DisposableEffect
import br.app.stagebook.ui.band.BandViewModel
import br.app.stagebook.ui.band.BandUi
import br.app.stagebook.ui.band.BandDetail
import br.app.stagebook.ui.band.BandActions
import br.app.stagebook.ui.web.WebEditorDetail
import br.app.stagebook.ui.web.WebEditorUi
import br.app.stagebook.ui.web.WebEditorViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import br.app.stagebook.ui.components.SpectrumView
import br.app.stagebook.player.StagePlayer
import br.app.stagebook.domain.Spectrum
import br.app.stagebook.domain.MixerLevels
import br.app.stagebook.ui.components.VerticalFader
import androidx.compose.foundation.layout.size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import br.app.stagebook.ui.components.MixerStrip
import br.app.stagebook.ui.components.HelpTip
import br.app.stagebook.ui.components.StatusNote
import br.app.stagebook.ui.components.StatusTone
import br.app.stagebook.ui.components.MixerChannelEditor
import br.app.stagebook.ui.components.label
import br.app.stagebook.domain.MixerConfig
import br.app.stagebook.ui.components.OptionDropdown
import br.app.stagebook.ui.components.lockedDim
import br.app.stagebook.domain.Voicings
import br.app.stagebook.ui.components.ChordDiagram
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import br.app.stagebook.domain.ImportSiteRules
import br.app.stagebook.data.model.ImportSite
import br.app.stagebook.data.model.ChordListPlace
import br.app.stagebook.data.model.Instrument
import br.app.stagebook.ui.stage.family
import br.app.stagebook.data.model.StageFont
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.LineHeightStyle
import br.app.stagebook.ui.stage.ChordText
import br.app.stagebook.domain.Contrast
import br.app.stagebook.data.Languages
import br.app.stagebook.data.AppLanguage
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import android.app.Activity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import br.app.stagebook.domain.MidiCode
import br.app.stagebook.data.MidiState
import br.app.stagebook.data.MidiFound
import android.os.Build
import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.stagebook.R
import br.app.stagebook.ui.installApk
import br.app.stagebook.data.model.Look
import br.app.stagebook.data.model.SectionLang
import br.app.stagebook.data.model.StageColumns
import br.app.stagebook.domain.PedalAction
import br.app.stagebook.ui.PedalHandler
import br.app.stagebook.domain.learnable
import br.app.stagebook.ui.components.ActionButton
import br.app.stagebook.ui.components.SwitchRow
import br.app.stagebook.ui.components.AppIcons
import br.app.stagebook.ui.components.ButtonTone
import br.app.stagebook.ui.components.CenteredContent
import br.app.stagebook.ui.components.ColorSwatchRow
import br.app.stagebook.ui.components.ConfirmDialog
import br.app.stagebook.ui.components.InfoDialog
import br.app.stagebook.ui.components.DarkPreview
import br.app.stagebook.ui.components.LightPreview
import br.app.stagebook.ui.components.ScreenHeader
import br.app.stagebook.ui.components.SettingsCard
import br.app.stagebook.ui.components.settingsItem
import br.app.stagebook.data.device.DeviceTweak
import br.app.stagebook.ui.components.SongListItem
import br.app.stagebook.ui.stage.ChordLook
import br.app.stagebook.ui.stage.lyricsAnnotated
import br.app.stagebook.ui.stage.rememberSectionNames
import br.app.stagebook.ui.theme.StagebookTheme
import br.app.stagebook.ui.theme.Sizes
import br.app.stagebook.ui.theme.Spacing
import br.app.stagebook.ui.theme.StagePalette
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    start: SettingsSection? = null,   // start: section open on entry (link from the alert)
    onLeave: (() -> Unit)? = null,   // set: only [start], on its own page, whose back arrow calls this (About from the rail's logo)
    onBack: (() -> Unit)? = null,   // set: the list of sections has a back arrow that calls this (Settings is a page of its own)
    focusItem: String? = null,   // the setting a search result in the side menu points at: it flashes on arrival
    onMenu: (() -> Unit)? = null,   // set: the page shows the menu's handle, as the stage does (the menu not pinned)
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clickApart by viewModel.clickApart.collectAsStateWithLifecycle()
    val installWaiting by br.app.stagebook.data.InstallResults.waiting.collectAsStateWithLifecycle()
    val clickTesting by viewModel.clickTesting.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // backup: pick the parts (all checked), then where to save the .stagebook file
    var backupParts by remember { mutableStateOf(br.app.stagebook.data.Backup.Part.entries.toSet()) }
    val backupSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(br.app.stagebook.data.Backup.MIME)) { uri ->
        uri?.let { viewModel.backupTo(it, backupParts) }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::inspectBackup) }
    // the external screen's own image (user, 22/11): copied to this device; a file that isn't an image is refused
    val externalRefused = stringResource(R.string.external_image_refused)
    val appMessage = br.app.stagebook.ui.components.LocalAppMessage.current
    val externalPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            if (viewModel.saveExternalImage(uri)) viewModel.setExternalIdle(br.app.stagebook.data.model.ExternalIdle.IMAGE) else appMessage.show(externalRefused)
        }
    }
    // the history of what was played, as a spreadsheet (user, 22/11): the period picked, then where to save it
    var historyPeriod by rememberSaveable { mutableStateOf(br.app.stagebook.domain.PlayHistory.Period.MONTH) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }   // the report, over Settings (user, 23/11)
    var historyView by rememberSaveable { mutableStateOf(br.app.stagebook.domain.PlayHistory.View.DAYS) }
    val historyColumns = br.app.stagebook.domain.PlayHistory.Columns(
        stringResource(R.string.history_col_date), stringResource(R.string.history_col_song), stringResource(R.string.history_col_artist),
        stringResource(R.string.history_col_setlist), stringResource(R.string.history_col_times),
    )
    // a spreadsheet where the comma is the decimal mark wants ';' between columns (it opened in one column otherwise)
    val historySeparator = if (java.text.DecimalFormatSymbols.getInstance(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).decimalSeparator == ',') ';' else ','
    val historySaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { viewModel.historyTo(it, historyPeriod, historyView, historyColumns, historySeparator) }
    }
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    // a file tapped outside the app takes the same path as one picked with Open file
    val linkedFile by SettingsLinks.file.collectAsStateWithLifecycle()
    LaunchedEffect(linkedFile) { linkedFile?.let { SettingsLinks.file.value = null; viewModel.inspectBackup(it) } }
    pendingRestore?.let { p ->
        BackupPartsDialog(
            title = stringResource(R.string.backup_open),
            confirmLabel = stringResource(R.string.backup_open_ok),
            available = p.contents.parts,
            onConfirm = viewModel::restore,
            onDismiss = viewModel::cancelRestore,
            warning = stringResource(R.string.backup_restore_warning),
        )
    }

    // the band came back from another device's file: here it's a device they never approved. A window held by the view
    // model, not the snackbar: restoring settings opens the screen again, and the snackbar goes with the old one.
    val bandAgain by viewModel.bandAgain.collectAsStateWithLifecycle()
    if (bandAgain) InfoDialog(stringResource(R.string.backup_restored), stringResource(R.string.backup_band_again), viewModel::bandAgainSeen)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { m ->
            val r = resources
            snackbar.showSnackbar(
                when (m) {
                    is SettingsMessage.Normalized -> r.getQuantityString(R.plurals.settings_normalized, m.count, m.count) +
                        if (m.unidentified > 0) " " + r.getQuantityString(R.plurals.settings_unidentified, m.unidentified, m.unidentified) else ""
                    is SettingsMessage.Imported -> r.getString(R.string.settings_imported, m.added, m.replaced)
                    SettingsMessage.ImportFailed -> r.getString(R.string.settings_import_failed)
                    SettingsMessage.ImportNewer -> r.getString(R.string.scan_newer)
                    SettingsMessage.BackupDone -> r.getString(R.string.backup_done)
                    SettingsMessage.BackupFailed -> r.getString(R.string.backup_failed)
                    is SettingsMessage.HistoryDone -> r.getQuantityString(R.plurals.history_done, m.lines, m.lines)
                    SettingsMessage.HistoryFailed -> r.getString(R.string.history_failed)
                    SettingsMessage.NotBackup -> r.getString(R.string.backup_not_backup)
                    SettingsMessage.RestoreFailed -> r.getString(R.string.backup_restore_failed)
                    is SettingsMessage.Restored -> {
                        // language and look apply when the screen opens again
                        if (m.restart) (context as? android.app.Activity)?.recreate()
                        // what wasn't song text stayed out: said, not hidden
                        if (m.skipped > 0) r.getString(R.string.backup_restored) + " " + r.getQuantityString(R.plurals.backup_skipped, m.skipped, m.skipped)
                        else r.getString(R.string.backup_restored)
                    }
                },
            )
        }
    }
    // pedal test: while settings are open, any button shows on the pedal card
    // with the keyboard up the keys are the text field's (Backspace was eaten here and the search never erased)
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val typing = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    PedalHandler { p ->
        if (!settingsPedalTakes(p.code, typing)) return@PedalHandler false
        if (p.learnable) viewModel.onKey(p)
        true
    }

    // install: the first time, Android must allow "install apps from this source" for Stagebook
    val install: () -> Unit = { viewModel.install(context) }
    LaunchedEffect(viewModel) { viewModel.install.collect { install() } }

    // Bluetooth MIDI pedal: searching asks for the Bluetooth permission (or location, on Android 9 to 11)
    val midiPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) viewModel.scanMidi()
    }
    var section by rememberSaveable { mutableStateOf(start) }
    // mixer meters: only with player mode on, the Player section open and the screen visible. Band: the network search
    // stays on while Settings → Band is open (so someone new can find this device).
    val bandVm: BandViewModel = hiltViewModel()
    val band by bandVm.ui.collectAsStateWithLifecycle()
    val bandActions = remember(bandVm) { bandVm.actions() }
    br.app.stagebook.ui.band.BandInviteShare(bandVm.inviteResults, band.name)
    val webVm: WebEditorViewModel = hiltViewModel()
    val web by webVm.ui.collectAsStateWithLifecycle()
    val advancedVm: AdvancedViewModel = hiltViewModel()
    val advanced by advancedVm.ui.collectAsStateWithLifecycle()
    val midiOutputs by viewModel.midiOutputs.collectAsStateWithLifecycle()
    // the plugged USB interface (its way, the power warning): read only while the player's card shows, and again when
    // the battery or the USB changes or the player switches the way by itself
    val usb by viewModel.usb.collectAsStateWithLifecycle()
    val usbChanges by br.app.stagebook.player.UsbRoutes.changes.collectAsStateWithLifecycle()
    val playerShown = section == SettingsSection.PLAYER && uiState.look.playerMode
    DisposableEffect(playerShown) {
        if (!playerShown) return@DisposableEffect onDispose { }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: Intent) = viewModel.refreshUsb()
        }
        val filter = android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        // the battery's state comes back at once (sticky): that is the first read
        androidx.core.content.ContextCompat.registerReceiver(context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        viewModel.refreshUsb()
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(usbChanges) { if (playerShown) viewModel.refreshUsb() }
    // read again every time the section opens and when coming back from Android's settings (battery request)
    val readsAndroid = section == SettingsSection.DEVICE || section == SettingsSection.PLAYER || section == SettingsSection.PAGE || section == SettingsSection.ABOUT
    LifecycleResumeEffect(readsAndroid) {
        // Device (Android settings), Player (its tweaks), Turn the page (screen timeout) and About (the update card asks
        // whether this is a Samsung with Auto Blocker)
        if (readsAndroid) advancedVm.refresh()
        onPauseOrDispose { }
    }
    // Do not disturb on stage: Android's permission, read again when coming back from its screen
    var dndGranted by remember { mutableStateOf(br.app.stagebook.data.device.StageQuiet.granted(context)) }
    LifecycleResumeEffect(Unit) {
        dndGranted = br.app.stagebook.data.device.StageQuiet.granted(context)
        onPauseOrDispose { }
    }
    fun openDndAccess() { runCatching { context.startActivity(br.app.stagebook.data.device.StageQuiet.accessScreen()) } }
    // without the local network permission (where Android has it) the system hides this device from the band (the S26
    // wasn't found, 31/10); asked again when Settings → Band opens, and the search restarts once it's given
    val localNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { bandVm.screenOpen(false); bandVm.screenOpen(true) }
    }
    LaunchedEffect(section == SettingsSection.BAND) {
        if (section == SettingsSection.BAND && br.app.stagebook.needsLocalNetwork(context)) localNetwork.launch(br.app.stagebook.LOCAL_NETWORK)
    }
    DisposableEffect(section == SettingsSection.BAND) {
        val open = section == SettingsSection.BAND
        bandVm.screenOpen(open)
        onDispose { if (open) bandVm.screenOpen(false) }
    }
    Box(Modifier.fillMaxSize()) {
        SettingsScreen(
            section = section,
            onSection = { section = it },
            onLeave = onLeave,
            onBack = onBack,
            focusItem = focusItem,
            onMenu = onMenu,
            uiState = uiState,
            actions = SettingsActions(
                onFont = viewModel::setFont,
                onTextColor = viewModel::setTextColor,
                onBackground = viewModel::setBackground,
                onBold = viewModel::setBold,
                onSectionColor = viewModel::setSectionColor,
                onShowSections = viewModel::setShowSections,
                onPdfInvert = viewModel::setPdfInvert,
                onDrawerHandle = viewModel::setDrawerHandle,
                onTranslateSections = viewModel::setTranslateSections,
                onProfile = viewModel::setProfile,
                onChordScale = viewModel::setChordScale,
                onSectionScale = viewModel::setSectionScale,
                onChordColor = viewModel::setChordColor,
                onHighlightColor = viewModel::setHighlightColor,
                onFontFamily = viewModel::setFontFamily,
                onChordFont = viewModel::setChordFont,
                onSectionFont = viewModel::setSectionFont,
                onInstrument = viewModel::setInstrument,
                onChordList = viewModel::setChordList,
                onChordTap = viewModel::setChordTap,
                onNormalize = viewModel::normalizeSections,
                // some Android builds have no Bluetooth screen to open: nothing happens instead of a crash (audit 01/11)
                onPairPedal = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } },
                onPedalAction = viewModel::setPedalAction,
                onPedalForget = viewModel::forgetPedalKey,
                onResetPedalKeys = viewModel::resetPedalKeys,
                onMidiScan = { if (viewModel.hasMidiPermissions()) viewModel.scanMidi() else midiPermissions.launch(viewModel.midiPermissions()) },
                onMidiChoose = viewModel::chooseMidi,
                onMidiForget = viewModel::forgetMidi,
                onMidiUsb = viewModel::setMidiUsb,
                midiOutputs = midiOutputs,
                onMidiOutputsOpen = viewModel::refreshMidiOutputs,
                onMidiOut = viewModel::setMidiOut,
                onSites = viewModel::setSites,
                onPlayerMode = viewModel::setPlayerMode,
                band = band,
                bandActions = bandActions,
                web = web,
                onWebEditorOn = viewModel::setWebEditorOn,
                onWebRemove = webVm::remove,
                advanced = advanced,
                usb = usb,
                onTweak = advancedVm::set,
                onBatteryFree = { runCatching { context.startActivity(advancedVm.batteryRequest()) } },
                onAutoBlocker = { br.app.stagebook.data.device.AutoBlocker.open(context) },
                onLanguage = { lang ->
                    if (lang != uiState.language) {
                        viewModel.setLanguage(lang)
                        (context as? Activity)?.recreate()   // the screens come back in the new language
                    }
                },
                onKeepScreenOn = viewModel::setKeepScreenOn,
                dndGranted = dndGranted,
                onStageDnd = { on ->
                    viewModel.setStageDnd(on)
                    if (on && !dndGranted) openDndAccess()
                },
                onDndAllow = ::openDndAccess,
                onTrackStops = viewModel::setTrackStops,
                onStopFade = viewModel::setStopFade,
                onTrimSilence = viewModel::setTrimSilence,
                onColumns = viewModel::setColumns,
                onStageMode = viewModel::setStageMode,
                onAutoScroll = viewModel::setAutoScroll,
                onChordPlay = viewModel::setChordPlay,
                onAnnounce = viewModel::setAnnounce,
                onExternalShow = viewModel::setExternalShow,
                onExternalIdle = { idle ->
                    if (idle == br.app.stagebook.data.model.ExternalIdle.IMAGE) externalPicker.launch("image/*")
                    else { viewModel.forgetExternalImage(); viewModel.setExternalIdle(idle) }
                },
                onEssential = viewModel::setEssential,
                onBandOn = viewModel::setBandOn,
                onInternetOn = viewModel::setInternetOn,
                onExtrasOn = viewModel::setExtrasOn,
                onReportsOn = viewModel::setReportsOn,
                onAutoTags = viewModel::autoTags,
                onBackup = { parts ->
                    backupParts = parts
                    backupSaver.launch("stagebook-backup-${java.time.LocalDate.now()}.${br.app.stagebook.data.Backup.EXTENSION}")
                },
                onRestore = { restorePicker.launch(arrayOf("*/*")) },
                onOpenHistory = { reportOpen = true },
                onEnrich = viewModel::enrich,
                onEnrichAgain = viewModel::enrichAgain,
                onStopEnrich = viewModel::stopEnrich,
                onFactoryReset = viewModel::factoryReset,
                onMetronome = viewModel::setMetronome,
                onMetronomeVolume = viewModel::setMetronomeVolume,
                onMetronomeShown = viewModel::setMetronomeShown,
                onMetronomeOut = viewModel::setMetronomeOut,
                onReadInterface = viewModel::readInterface,
                onMetronomeMenu = viewModel::probeClickRoute,
                clickApart = clickApart || !usb.androidOr(uiState.look.usbViaAndroid),
                clickTesting = clickTesting,
                onClickTest = viewModel::toggleClickTest,
                onClickTestStop = viewModel::stopClickTest,
                onUsbViaAndroid = viewModel::setUsbViaAndroid,
                onCheckUpdate = viewModel::checkUpdate,
                onOpenLink = { url -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) } },
                // the help lives on the web, in the app's language (user, 01/11): with no internet, a notice instead
                onOpenHelp = {
                    if (br.app.stagebook.data.Connectivity.isOnline(context)) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, resources.getString(R.string.help_url).toUri())) }
                    else scope.launch { snackbar.showSnackbar(resources.getString(R.string.about_help_offline)) }
                },
                onDownloadUpdate = viewModel::downloadUpdate,
                onInstallUpdate = install,
                installWaiting = installWaiting,
            ),
        )
        // the report covers Settings, which stays as it was left under it; the history is read only while it shows
        if (reportOpen) {
            val history by viewModel.history.collectAsStateWithLifecycle()
            BackHandler { reportOpen = false }
            androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PlayReportScreen(
                    history, historyPeriod, { historyPeriod = it },
                    view = historyView, onView = { historyView = it },
                    onExport = { _, _ -> historySaver.launch("stagebook-${resources.getString(R.string.history_file)}-${java.time.LocalDate.now()}.csv") },
                    onBack = { reportOpen = false },
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    val pending by viewModel.pendingImport.collectAsStateWithLifecycle()
    pending?.let { p ->
        ConfirmDialog(
            pluralStringResource(R.plurals.settings_import_confirm, p.lyricsChanged, p.lyricsChanged, p.added),
            stringResource(R.string.backup_open_ok),
            onConfirm = viewModel::confirmImport,
            onDismiss = viewModel::cancelImport,
        )
    }
}

/** Every interaction on the settings screen (one parameter instead of eleven). */
data class SettingsActions(
    val onFont: (Float) -> Unit = {},
    val onTextColor: (Int) -> Unit = {},
    val onBackground: (Int) -> Unit = {},
    val onBold: (Boolean) -> Unit = {},
    val onSectionColor: (Int) -> Unit = {},
    val onShowSections: (Boolean) -> Unit = {},
    val onPdfInvert: (Boolean) -> Unit = {},
    val onDrawerHandle: (Float, Boolean) -> Unit = { _, _ -> },
    val onTranslateSections: (Boolean) -> Unit = {},
    val onProfile: (SongProfile) -> Unit = {},
    val onChordScale: (Float) -> Unit = {},
    val onSectionScale: (Float) -> Unit = {},
    val onChordColor: (Int) -> Unit = {},
    val onHighlightColor: (Int) -> Unit = {},
    val onFontFamily: (StageFont) -> Unit = {},
    val onChordFont: (StageFont) -> Unit = {},
    val onSectionFont: (StageFont) -> Unit = {},
    val onInstrument: (Instrument) -> Unit = {},
    val onChordList: (ChordListPlace) -> Unit = {},
    val onChordTap: (Boolean) -> Unit = {},
    val onNormalize: () -> Unit = {},
    val onPairPedal: () -> Unit = {},
    val onPedalAction: (Int, PedalAction) -> Unit = { _, _ -> },
    val onPedalForget: (Int) -> Unit = {},
    val onResetPedalKeys: () -> Unit = {},
    val onMidiScan: () -> Unit = {},
    val onMidiChoose: (MidiFound) -> Unit = {},
    val onMidiForget: () -> Unit = {},
    val onMidiUsb: (Boolean) -> Unit = {},
    val midiOutputs: List<br.app.stagebook.data.MidiOutput> = emptyList(),
    val onMidiOutputsOpen: () -> Unit = {},
    val onMidiOut: (br.app.stagebook.data.MidiOutput?) -> Unit = {},
    val onLanguage: (AppLanguage) -> Unit = {},
    val onSites: (kind: SiteKind, sites: List<ImportSite>) -> Unit = { _, _ -> },
    val onPlayerMode: (Boolean) -> Unit = {},
    // Settings → Band: the band state (BandViewModel) and what the screen does
    val band: BandUi = BandUi(),
    val bandActions: BandActions = BandActions(),
    // Settings → Editor on the computer (T37)
    val web: WebEditorUi = WebEditorUi(),
    val onWebEditorOn: (Boolean) -> Unit = {},
    val onWebRemove: (String) -> Unit = {},
    // Settings → Advanced (31/10)
    val advanced: AdvancedUi = AdvancedUi(),
    // Settings → USB output: the plugged interface's way and power (09/11)
    val usb: br.app.stagebook.player.UsbOutputUi = br.app.stagebook.player.UsbOutputUi(),
    val onTweak: (br.app.stagebook.data.device.DeviceTweak, Boolean) -> Unit = { _, _ -> },
    val onBatteryFree: () -> Unit = {},
    val onAutoBlocker: () -> Unit = {},
    val onKeepScreenOn: (Boolean) -> Unit = {},
    val dndGranted: Boolean = true,
    val onStageDnd: (Boolean) -> Unit = {},
    val onDndAllow: () -> Unit = {},
    val onTrackStops: (Boolean) -> Unit = {},
    val onStopFade: (Int) -> Unit = {},
    val onTrimSilence: (Boolean) -> Unit = {},
    val onColumns: (StageColumns) -> Unit = {},
    val onStageMode: (br.app.stagebook.data.model.StageMode) -> Unit = {},
    val onAutoScroll: (Int) -> Unit = {},
    val onChordPlay: (br.app.stagebook.data.model.ChordPlayMode) -> Unit = {},
    val onAnnounce: (Boolean) -> Unit = {},
    val onExternalShow: (br.app.stagebook.data.model.ExternalShow) -> Unit = {},
    val onExternalIdle: (br.app.stagebook.data.model.ExternalIdle) -> Unit = {},   // IMAGE: picks the image first
    val onEssential: (Boolean) -> Unit = {},
    val onBandOn: (Boolean) -> Unit = {},
    val onInternetOn: (Boolean) -> Unit = {},
    val onExtrasOn: (Boolean) -> Unit = {},
    val onBackup: (Set<br.app.stagebook.data.Backup.Part>) -> Unit = {},
    val onOpenHistory: () -> Unit = {},
    val onEnrich: () -> Unit = {},
    val onEnrichAgain: () -> Unit = {},   // the songs looked up before with no luck, once more
    val onStopEnrich: () -> Unit = {},
    val onAutoTags: (national: String, international: String, language: String, preview: Boolean) -> Pair<Int, Int> = { _, _, _, _ -> 0 to 0 },
    val onRestore: () -> Unit = {},
    val onFactoryReset: () -> Unit = {},
    val onMetronome: (count: Boolean, sound: Boolean, glow: Boolean, glowColor: Int) -> Unit = { _, _, _, _ -> },
    val onMetronomeVolume: (Int) -> Unit = {},
    val onMetronomeShown: (Boolean) -> Unit = {},
    val onMetronomeOut: (br.app.stagebook.domain.MetronomeOut) -> Unit = {},
    val onReadInterface: () -> Unit = {},
    val onMetronomeMenu: () -> Unit = {},
    val clickApart: Boolean = true,
    val clickTesting: Boolean = false,
    val onClickTest: () -> Unit = {},
    val onClickTestStop: () -> Unit = {},
    val onUsbViaAndroid: (Boolean) -> Unit = {},
    val onCheckUpdate: () -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
    val onOpenHelp: () -> Unit = {},
    val onReportsOn: (Boolean) -> Unit = {},
    val onDownloadUpdate: () -> Unit = {},
    val onInstallUpdate: () -> Unit = {},
    val installWaiting: Boolean = false,   // the install is with Android: Install stays off until it answers
)

/**
 * Settings groups, by task (user, 14/11): in the order a musician reaches for them, then the app itself. The list on the
 * left on tablets, one page per group on phones. The names of the old subjects live on in [fromSaved] for resume points.
 */
enum class SettingsSection(@StringRes val title: Int, val icon: ImageVector) {
    LYRICS(R.string.settings_appearance, AppIcons.FormatSize),   // how the lyrics and chords look, preview pinned on top
    PAGE(R.string.group_page, AppIcons.Slideshow),   // turn or scroll, the pedal, what the device does during the show
    CHORDS(R.string.group_chords, AppIcons.Piano),   // instrument, diagram, sound and list of chords
    PLAYER(R.string.metro_player_title, AppIcons.Metronome),   // metronome, player, USB output
    LIBRARY(R.string.settings_library, AppIcons.Folder),   // import sites, tidy up, backup, erase everything (last)
    BAND(R.string.settings_band, AppIcons.Group),   // band, internet, telling OBS, editing on the computer
    DEVICE(R.string.group_device, AppIcons.Smartphone),   // essential mode, language, Android settings
    ABOUT(R.string.settings_about, AppIcons.Info);   // always last and apart: the app, update, privacy, code, support

    companion object {
        /**
         * The group for a name saved by an earlier version (a resume point, a link): the ten old subjects map to the group
         * that holds their content now; an unknown name gives null (the list), never a crash.
         */
        fun fromSaved(name: String): SettingsSection? = when (name) {
            "METRONOME" -> PLAYER
            "PEDAL" -> PAGE
            "IMPORT" -> LIBRARY
            "WEB_EDITOR" -> BAND
            "ESSENTIAL", "ADVANCED" -> DEVICE
            else -> entries.firstOrNull { it.name == name }
        }
    }
}

/**
 * One section on its own page: the header, the pinned preview, then the content that scrolls. [onBack] null: no arrow
 * (opened from the side menu, user 19/11: the page is full screen like the stage, and the menu's handle leaves it).
 * The same margin on both sides: the handle sits over the edge, as on the stage (user, 19/11: a wider margin on its
 * side was one too many).
 */
@Composable
private fun SectionPage(open: SettingsSection, uiState: SettingsUiState, actions: SettingsActions, draft: StageDraft, onBack: (() -> Unit)?) {
    // full width, like the rest of Settings beside the rail (user, 03/11)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxHeight().padding(horizontal = Spacing.m)) {
            ScreenHeader(stringResource(open.titleOf(uiState.look)), Modifier.padding(top = Spacing.s, bottom = Spacing.m), onBack = onBack)
            val scroll = rememberScrollState()
            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                SectionDetail(open, uiState, actions, draft, scroll)
                Spacer(Modifier.height(Spacing.l))
            }
        }
    }
}

/** What reaches Settings from outside the app. */
object SettingsLinks {
    /** A `.stagebook` file tapped outside the app, already checked: Open file shows its parts. */
    val file = kotlinx.coroutines.flow.MutableStateFlow<android.net.Uri?>(null)
}

/** The group's name: fixed (the old item changed its name with the state, which the help could not follow). */
@StringRes
fun SettingsSection.titleOf(@Suppress("UNUSED_PARAMETER") look: Look): Int = title

/** The group's icon. */
fun SettingsSection.iconOf(@Suppress("UNUSED_PARAMETER") look: Look): ImageVector = icon

/**
 * Essential mode (T19): a group leaves the list only when all its cards are gone. Chords: with "Lyrics only" the diagrams
 * and chord options have nothing to show. Player and metronome: extras or player. Band and computer: the band, the
 * internet, telling OBS (extras) or the editor on the computer (everything but essential mode).
 */
fun SettingsSection.shown(look: Look): Boolean = when (this) {
    SettingsSection.PLAYER -> look.extrasOn || look.playerMode
    SettingsSection.BAND -> look.bandOn || look.internetOn || look.extrasOn || !look.essential
    else -> true
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    section: SettingsSection? = null,
    onSection: (SettingsSection?) -> Unit = {},
    onLeave: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    focusItem: String? = null,
    onMenu: (() -> Unit)? = null,
) {
    // the search: its text survives a rotation; what a result opened flashes once (the focus is cleared after)
    var query by rememberSaveable { mutableStateOf("") }
    val resources = LocalResources.current
    // a State handed down (not its value): the screen never reads it while composing, only the item that flashes does;
    // a result found in the side menu arrives with its item and flashes as one found here
    val focus = remember { mutableStateOf<br.app.stagebook.ui.components.SettingsFocus?>(null) }
    LaunchedEffect(Unit) {
        val found = focusItem?.let(::settingsItemById) ?: return@LaunchedEffect
        // after the page is laid out: before that there is nothing to bring into view
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        focus.value = br.app.stagebook.ui.components.SettingsFocus(resources.getString(found.card), 1, found.id)
    }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { focus.value }.collectLatest { if (it != null) { delay(2500); focus.value = null } }
    }
    val search = SettingsSearch(
        query, { query = it },
        IndexCtx(uiState.look, uiState.midi.supported, actions.advanced, br.app.stagebook.ui.components.nationalTagsShown()),
    ) { hit ->
        // a hidden item opens the place that turns it on (never changes the setting itself); a visible one, its own place
        val target = hit.hide?.opens?.let(::settingsItemById) ?: hit.item
        focus.value = br.app.stagebook.ui.components.SettingsFocus(resources.getString(target.card), (focus.value?.nonce ?: 0) + 1, target.id)
        onSection(target.group)
    }
    // the system's Back closes the search before it leaves the list
    BackHandler(enabled = query.isNotEmpty() && section == null && onLeave == null) { query = "" }
    androidx.compose.runtime.CompositionLocalProvider(br.app.stagebook.ui.components.LocalSettingsFocus provides focus) {
    Crossfade(uiState.loading, modifier.fillMaxSize(), label = "settings") { loading ->
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Crossfade
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // what the sliders show while being dragged (saved on release), read by the pinned preview and the sliders
            val draft = remember(uiState.look.fontSp, uiState.look.sectionScale, uiState.look.chordScale) {
                StageDraft(uiState.look.fontSp, uiState.look.sectionScale, uiState.look.chordScale)
            }
            val alone = section?.takeIf { onLeave != null }
            if (alone != null && onLeave != null) {
                // one group, full screen like the stage (user, 19/11): no arrow, the menu's handle on its edge; Android's
                // back still leaves
                val right = uiState.look.drawerHandleRight
                SectionPage(alone, uiState, actions, draft, onBack = null)
                if (onMenu != null) {
                    br.app.stagebook.ui.stage.StageDrawerHandle(
                        onMenu, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surface, uiState.look.drawerHandleY,
                        actions.onDrawerHandle, Modifier.fillMaxSize(), right = right,
                    )
                }
            } else if (maxWidth >= Sizes.contentMax) {
                // tablet in landscape: fixed list on the left, open section on the right
                val open = section ?: SettingsSection.LYRICS
                Row(Modifier.fillMaxSize()) {
                    SectionList(uiState, open, onSection, Modifier.width(Sizes.settingsList).fillMaxHeight(), band = actions.band, search = search, onBack = onBack)
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = Spacing.m),
                    ) {
                        // fixed header; only the content scrolls
                        ScreenHeader(stringResource(open.titleOf(uiState.look)), Modifier.padding(top = Spacing.s, bottom = Spacing.m))
                        val scroll = androidx.compose.runtime.key(open) { rememberScrollState() }   // each group opens at its top
                        Column(Modifier.weight(1f).verticalScroll(scroll)) {
                            SectionDetail(open, uiState, actions, draft, scroll)
                            Spacer(Modifier.height(Spacing.l))
                        }
                    }
                }
            } else {
                BackHandler(enabled = section != null) { onSection(null) }
                Crossfade(section, label = "section") { open ->
                    if (open == null) {
                        SectionList(uiState, null, onSection, Modifier.fillMaxSize(), band = actions.band, search = search, onBack = onBack)
                    } else {
                        SectionPage(open, uiState, actions, draft, onBack = { onSection(null) })
                    }
                }
            }
        }
    }
    }
}

/**
 * Settings in the side menu (user, 19/11): the groups and the search, nothing else. A group, or a search result, opens
 * on its own page, full screen like the stage ([onOpen] with the result's item, which flashes there).
 */
@Composable
fun SettingsMenuRoute(onOpen: (SettingsSection, item: String?) -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // only read here: the band's search on the network runs with its page open, not with the menu
    val bandVm: BandViewModel = hiltViewModel()
    val band by bandVm.ui.collectAsStateWithLifecycle()
    val advancedVm: AdvancedViewModel = hiltViewModel()
    val advanced by advancedVm.ui.collectAsStateWithLifecycle()
    SettingsMenu(uiState, onOpen, band = band, advanced = advanced)
}

@Composable
fun SettingsMenu(uiState: SettingsUiState, onOpen: (SettingsSection, item: String?) -> Unit, modifier: Modifier = Modifier, band: BandUi = BandUi(), advanced: AdvancedUi = AdvancedUi()) {
    var query by rememberSaveable { mutableStateOf("") }
    val search = SettingsSearch(
        query, { query = it },
        IndexCtx(uiState.look, uiState.midi.supported, advanced, br.app.stagebook.ui.components.nationalTagsShown()),
    ) { hit ->
        // a hidden item opens the place that turns it on, as on the page
        val target = hit.hide?.opens?.let(::settingsItemById) ?: hit.item
        onOpen(target.group, target.id)
    }
    BackHandler(enabled = query.isNotEmpty()) { query = "" }
    if (uiState.loading) Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    else SectionList(uiState, null, { onOpen(it, null) }, modifier.fillMaxSize(), band = band, search = search)
}

/** The search over the settings: the text, the items that can show now, and what tapping a result does. */
/** Whether the pedal test takes this key: not the system's, and not while the keyboard is up for a text field. */
internal fun settingsPedalTakes(keyCode: Int, typing: Boolean): Boolean =
    !typing && keyCode !in setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)

internal const val SEARCH_DEBOUNCE_MS = 120L

internal class SettingsSearch(val query: String, val onQuery: (String) -> Unit, val ctx: IndexCtx, val onOpen: (SettingsHit) -> Unit)

@Composable
private fun SectionList(
    uiState: SettingsUiState, selected: SettingsSection?, onSection: (SettingsSection) -> Unit, modifier: Modifier = Modifier,
    band: BandUi = BandUi(), search: SettingsSearch? = null, onBack: (() -> Unit)? = null,
) {
    CenteredContent(modifier) {
        Column(Modifier.fillMaxHeight().padding(horizontal = Spacing.m)) {
            ScreenHeader(stringResource(R.string.settings_title), Modifier.padding(top = Spacing.s, bottom = Spacing.s), onBack = onBack)
            if (search != null) {
                br.app.stagebook.ui.components.SearchField(
                    search.query, search.onQuery, stringResource(R.string.settings_search_hint), Modifier.padding(bottom = Spacing.s),
                    label = stringResource(R.string.settings_search_label),
                )
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (search != null && search.query.isNotBlank()) {
                    val resources = LocalResources.current
                    val index = remember(resources) { SettingsSearchIndex(resources) }
                    // typing fast: the list follows ~120 ms after the last key, not on every one (as the song search)
                    var shown by remember { mutableStateOf(search.query) }
                    LaunchedEffect(search.query) { if (shown != search.query) { delay(SEARCH_DEBOUNCE_MS); shown = search.query } }
                    val hits = remember(shown, search.ctx, index) { index.search(shown, search.ctx) }
                    if (hits.isEmpty()) Text(stringResource(R.string.settings_search_none), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.m))
                    hits.forEach { SearchResultRow(it) { search.onOpen(it) } }
                } else SettingsSection.entries.filter { it.shown(uiState.look) }.forEach { s ->
                    SongListItem(
                        title = stringResource(s.titleOf(uiState.look)),
                        subtitle = summary(s, uiState, band),
                        subtitleLines = 2,
                        onClick = { onSection(s) },
                        containerColor = if (s == selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        leading = {
                            Icon(s.iconOf(uiState.look), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailing = if (selected == null) ({
                            Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }) else null,
                    )
                }
                // room under the last item: on a phone "About" ended against the bottom bar, its edge cut by it (user, 13/11)
                Spacer(Modifier.height(Spacing.s))
            }
        }
    }
}

/** One result: the group's icon, the name, "Group › Card" in the accent color and a line of explanation. */
@Composable
private fun SearchResultRow(hit: SettingsHit, onClick: () -> Unit) {
    val path = hit.groupName + " › " + (hit.subgroup?.let { "$it › " } ?: "") + hit.card + if (hit.inHelp) " · " + stringResource(R.string.search_in_help) else ""
    // hidden by the mode or the profile: dimmed, with the reason; tapping opens where it is turned on
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).alpha(if (hit.hide != null) 0.6f else 1f).clickable(onClick = onClick)
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(hit.item.group.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(hit.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(path, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            (hit.reason ?: hit.detail)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

/** Summary of each group in the list: one line, what applies right now. */
@Composable
private fun summary(s: SettingsSection, ui: SettingsUiState, band: BandUi): String = when (s) {
    // "Lyrics only" shows in the summary, so it's found without opening (user, 02/11)
    SettingsSection.LYRICS -> (if (ui.look.chords) "" else stringResource(R.string.settings_lyrics_only) + " · ") +
        stringResource(R.string.settings_font_size, ui.look.fontSp.roundToInt()) +
        if (ui.look.bold) " · " + stringResource(R.string.settings_bold_short) else ""
    SettingsSection.PAGE -> stringResource(R.string.group_page_summary)
    SettingsSection.CHORDS -> stringResource(R.string.group_chords_summary)
    SettingsSection.PLAYER -> listOfNotNull(
        if (ui.look.extrasOn) stringResource(if (ui.look.metroShown) R.string.metro_summary_shown else R.string.metro_summary_hidden) else null,
        if (ui.look.playerMode) stringResource(R.string.settings_player_on_short) else null,
    ).joinToString(" · ")
    SettingsSection.LIBRARY -> br.app.stagebook.ui.components.songCountText(ui.songCount) + " · " +
        br.app.stagebook.ui.components.setCountText(ui.setCount)
    SettingsSection.BAND -> listOfNotNull(
        if (ui.look.bandOn || ui.look.internetOn) {
            if (band.members.isEmpty()) stringResource(R.string.settings_band_none)
            else pluralStringResource(R.plurals.settings_band_short, band.members.size, band.members.size)
        } else null,
        if (!ui.look.essential) stringResource(if (ui.look.webEditorOn) R.string.group_band_editor_on else R.string.group_band_editor_off) else null,
    ).joinToString(" · ")
    SettingsSection.DEVICE -> stringResource(R.string.group_device_summary)
    SettingsSection.ABOUT -> stringResource(R.string.settings_update_installed, ui.version) +
        if (ui.look.internetOn && ui.update is UpdateState.Available) " · " + stringResource(R.string.settings_update_new_short) else ""
}

@Composable
private fun SectionDetail(section: SettingsSection, uiState: SettingsUiState, actions: SettingsActions, draft: StageDraft, scroll: androidx.compose.foundation.ScrollState) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        when (section) {
            SettingsSection.LYRICS -> LyricsDetail(uiState.look, actions, draft, scroll)
            SettingsSection.PAGE -> PageDetail(uiState, actions)
            SettingsSection.CHORDS -> {
                // how the chords look on the lyrics, with their own preview held on top while their card passes (user, 22/11)
                br.app.stagebook.ui.components.StickyPreview(scroll, { StagePreviewBox(uiState.look, draft, "chordsPreview") }) {
                    ChordsLookCard(uiState.look, actions, draft)
                }
                ChordShapesCard(uiState.look, actions)
            }
            SettingsSection.PLAYER -> {
                // the metronome card leads (its own name says what it is); the backing track's cards under their subtitle
                if (uiState.look.extrasOn) MetronomeDetail(uiState.look, actions)
                if (uiState.look.playerMode) {
                    if (uiState.look.extrasOn) br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_player))
                    PlayerDetail(uiState.look, actions)
                }
            }
            SettingsSection.LIBRARY -> LibraryDetail(uiState, actions)
            SettingsSection.BAND -> {
                // subtitles (user, 22/11): playing together, what goes out to other screens and apps, editing on the computer
                if (uiState.look.bandOn || uiState.look.internetOn) {
                    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_band))
                    BandDetail(actions.band, actions.bandActions, lan = uiState.look.bandOn, internet = uiState.look.internetOn)
                }
                // what goes out of the app to other screens, apps and gear (user, 22/11: the songs' MIDI with them)
                if (uiState.look.extrasOn) br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_broadcast))
                AnnounceCard(uiState.look, actions)
                ExternalScreenCard(uiState.look, actions)
                if (uiState.midi.supported && uiState.look.extrasOn) MidiOutCard(uiState.look, actions)
                if (!uiState.look.essential) {
                    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_computer))
                    WebEditorDetail(uiState.look.webEditorOn, actions.web, actions.onWebEditorOn, actions.onWebRemove)
                }
            }
            SettingsSection.DEVICE -> {
                EssentialDetail(uiState.look, actions)
                LanguageDetail(uiState.language, actions)
                // Android's own settings, with the permission that unlocks them first (user, 22/11)
                br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_android))
                AdvancedDetail(actions.advanced, actions.onTweak)
            }
            SettingsSection.ABOUT -> AboutDetail(uiState, actions)
        }
    }
}

/** What the stage look sliders show while dragged (they save on release): the pinned preview follows them live. */
@Stable
internal class StageDraft(fontSp: Float, sectionScale: Float, chordScale: Float) {
    var font by mutableFloatStateOf(fontSp)
    var sectionScale by mutableFloatStateOf(sectionScale)
    var chordScale by mutableFloatStateOf(chordScale)
}

/**
 * The stage preview with the look being set, so every change shows right away (user, 01/11). It stays on top while its
 * cards scroll under it and goes up with the page after them ([br.app.stagebook.ui.components.StickyPreview], 22/11).
 */
@Composable
private fun StagePreviewBox(look: Look, draft: StageDraft, tag: String) {
    // fixed height: changing the size doesn't move the screen; on a wide screen the box is taller, so the miniature
    // (sized so 72 fits) stays close to the real size (30/10)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Surface(
            color = Color(look.bg),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(if (maxWidth >= Sizes.wideScreen) Sizes.fontPreviewWide else Sizes.fontPreview).testTag(tag),
        ) {
            StagePreview(look.copy(sectionScale = draft.sectionScale, chordScale = draft.chordScale), draft.font, Modifier.padding(Spacing.m).clipToBounds().stageMiniature(draft.font), R.string.settings_preview_size_text)
        }
    }
}

@Composable
private fun LyricsDetail(look: Look, actions: SettingsActions, draft: StageDraft, scroll: androidx.compose.foundation.ScrollState) {
    // everything about how the lyrics look in one card (user, 01/11: the size was far from the colors and the font);
    // the preview stays on top while the lyrics and section title cards pass, then goes up with the page (user, 22/11)
    br.app.stagebook.ui.components.StickyPreview(scroll, { StagePreviewBox(look, draft, "lyricsPreview") }) {
    SettingsCard(stringResource(R.string.settings_lyrics_card), help = stringResource(R.string.settings_font_help)) {
        Text(stringResource(R.string.settings_font_size, draft.font.roundToInt()), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = draft.font,
            onValueChange = { draft.font = it },
            onValueChangeFinished = { actions.onFont(draft.font) },
            valueRange = Look.MIN_FONT..Look.MAX_FONT,
            steps = (Look.MAX_FONT - Look.MIN_FONT).toInt() - 1,
            modifier = Modifier.settingsItem("font_size"),
        )
        // the lyrics font (dropdown, written in the font itself) and bold
        FontPicker(look.font, actions.onFontFamily, R.string.settings_font_lyrics, "font_lyrics")
        SwitchRow(stringResource(R.string.settings_bold), look.bold, actions.onBold, Modifier.settingsItem("bold"))
        Text(stringResource(R.string.settings_text_color), style = MaterialTheme.typography.bodyLarge)
        ColorSwatchRow(StagePalette.text, look.fg, actions.onTextColor, Modifier.settingsItem("text_color"))
        // highlighted phrases (==…==): every option see-through, the lyrics show through (user, 01/11)
        Text(stringResource(R.string.settings_highlight_color), style = MaterialTheme.typography.bodyLarge)
        ColorSwatchRow(StagePalette.highlight, look.highlightColor, actions.onHighlightColor, Modifier.settingsItem("highlight_color"))
        Text(stringResource(R.string.settings_background), style = MaterialTheme.typography.bodyLarge)
        ColorSwatchRow(StagePalette.background, look.bg, actions.onBackground, Modifier.settingsItem("background"))
        LegibilityWarnings(look)
    }
    // section titles under the same preview; the chords' look moved to Chords, with its own preview (user, 22/11)
    SectionsDetail(look, actions, draft)
    }
    // the handle's side has no switch: held and dragged to the other edge, it moves there (user, 19/11)
    // a song that is a PDF: its colours turned over (the song's own switch is in its editor)
    SettingsCard(stringResource(R.string.settings_pdf_card), help = stringResource(R.string.settings_pdf_invert_help)) {
        SwitchRow(stringResource(R.string.settings_pdf_invert), look.pdfInvert, actions.onPdfInvert, Modifier.settingsItem("pdf_invert"))
    }
}

/**
 * Turn the page (user, 14/11): the mode (turn or scroll, speed, columns), the pedal and MIDI, and what the device does
 * during the show. Turning pages is the default; in both modes the pedal and a tap move one step.
 */
@Composable
private fun PageDetail(uiState: SettingsUiState, actions: SettingsActions) {
    val look = uiState.look
    // subtitles (user, 22/11): how the page moves, the pedal, what the device does during the show
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_page))
    SettingsCard(stringResource(R.string.settings_page_mode), help = stringResource(R.string.settings_stage_mode_help)) {
        Text(stringResource(R.string.settings_stage_mode), style = MaterialTheme.typography.bodyLarge)
        br.app.stagebook.ui.components.SegmentedChoice(
            listOf(br.app.stagebook.ui.components.Choice(br.app.stagebook.data.model.StageMode.PAGES, R.string.settings_stage_mode_pages), br.app.stagebook.ui.components.Choice(br.app.stagebook.data.model.StageMode.SCROLL, R.string.settings_stage_mode_scroll)),
            look.stageMode, actions.onStageMode, Modifier.settingsItem("stage_mode"),
        )
        if (look.stageMode == br.app.stagebook.data.model.StageMode.SCROLL) {
            var level by remember(look.autoScroll) { mutableFloatStateOf(look.autoScroll.toFloat()) }
            Text(stringResource(R.string.settings_auto_scroll, level.roundToInt()), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = level,
                onValueChange = { level = it },
                onValueChangeFinished = { actions.onAutoScroll(level.roundToInt()) },
                valueRange = 1f..Look.MAX_AUTO_SCROLL.toFloat(),
                steps = Look.MAX_AUTO_SCROLL - 2,
                modifier = Modifier.settingsItem("auto_scroll"),
            )
            InfoText(stringResource(R.string.settings_auto_scroll_help))
        }
        if (look.stageMode == br.app.stagebook.data.model.StageMode.PAGES) {
            PageColumns(look, actions)
            InfoText(stringResource(R.string.settings_columns_help))
        }
    }
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_pedal))
    PedalDetail(uiState, actions)
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_show))
    // the screen stays on with the app open (it was in its own Screen item)
    SettingsCard(stringResource(R.string.settings_during_show), help = stringResource(R.string.settings_keep_screen_on_help)) {
        SwitchRow(stringResource(R.string.settings_keep_screen_on), look.keepScreenOn, actions.onKeepScreenOn, Modifier.settingsItem("keep_screen_on"))
        val missing = look.stageDnd && !actions.dndGranted
        SwitchRow(
            stringResource(R.string.settings_stage_dnd), look.stageDnd, actions.onStageDnd, Modifier.settingsItem("stage_dnd"),
            detail = stringResource(if (missing) R.string.settings_stage_dnd_missing else R.string.settings_stage_dnd_detail),
        )
        if (missing) ActionButton(stringResource(R.string.stage_dnd_allow), actions.onDndAllow, Modifier.settingsItem("stage_dnd"), icon = AppIcons.VolumeOff, tone = ButtonTone.Tonal)
        // Android's own screen timeout sits next to keeping the screen on (user, 14/11); only where the device has it
        Tweaks(actions.advanced, DeviceTweak.Group.BATTERY, actions.onTweak, only = DeviceTweak.SCREEN_TIMEOUT)
    }
}

/** "Split into columns: Automatic | Never | Always", each with a picture of the page (lines whole or in two blocks). */
@Composable
private fun PageColumns(look: Look, actions: SettingsActions) {
        Text(stringResource(R.string.settings_columns), style = MaterialTheme.typography.bodyLarge)
        br.app.stagebook.ui.components.SegmentedChoice(
            listOf(
                br.app.stagebook.ui.components.Choice(StageColumns.AUTO, R.string.settings_columns_auto, AppIcons.AutoColumns),
                br.app.stagebook.ui.components.Choice(StageColumns.ONE, R.string.settings_columns_never, AppIcons.OneColumn),
                br.app.stagebook.ui.components.Choice(StageColumns.TWO, R.string.settings_columns_always, AppIcons.TwoColumns),
            ),
            look.columns, actions.onColumns, Modifier.settingsItem("columns"),
        )
}

/** Stage preview with the chosen look (lyrics, section and chords), at size [font]. */
@Composable
private fun StagePreview(look: Look, font: Float, modifier: Modifier = Modifier, @StringRes sample: Int = R.string.settings_preview_text) {
    val style = br.app.stagebook.ui.stage.stageTextStyle(look, font)
    ChordText(
        lyricsAnnotated(
            stringResource(sample),
            rememberSectionNames(look.translateSections),
            Color(look.sectionColor),
            look.showSections,
            ChordLook(look.chords, look.chordScale, Color(look.chordColor)),
            look.sectionScale,
            look.sectionFont.family,
            Color(look.highlightColor),
        ),
        style = style,
        chordStyle = br.app.stagebook.ui.stage.stageChordStyle(style, look),
        modifier = modifier,
    )
}

/**
 * The sample as a miniature of the stage: one fixed reduction, chosen so that even at [Look.MAX_FONT] the whole sample
 * fits in the box (height and width). The size still grows with the slider, in the same proportion, and nothing gets cut. Lines don't
 * wrap, so the height grows exactly with [font].
 */
private fun Modifier.stageMiniature(font: Float) = layout { measurable, constraints ->
    val sample = measurable.measure(Constraints())
    val growth = Look.MAX_FONT / font
    val scale = minOf(1f, constraints.maxHeight / (sample.height * growth), constraints.maxWidth / (sample.width * growth))
    layout(constraints.maxWidth, constraints.maxHeight) {
        sample.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/**
 * Warns when a stage color will vanish into the background (same or too similar, contrast below [Contrast.LEGIBLE]):
 * lyrics, section titles and chords (only if shown). Only a warning; the choice is the user's.
 */
@Composable
private fun LegibilityWarnings(look: Look) {
    val problems = buildList {
        if (!Contrast.legible(look.fg, look.bg)) add(R.string.settings_illegible_lyrics)
        if (look.showSections && !Contrast.legible(look.sectionColor, look.bg)) add(R.string.settings_illegible_sections)
        if (look.chords && !Contrast.legible(look.chordColor, look.bg)) add(R.string.settings_illegible_chords)
        // the lyrics over the marker, as the screen shows it on this background (user, 01/11)
        if (!Contrast.legible(look.fg, Contrast.over(look.highlightColor, look.bg))) add(R.string.settings_illegible_highlight)
    }
    problems.forEach { msg -> br.app.stagebook.ui.components.StatusNote(stringResource(msg), br.app.stagebook.ui.components.StatusTone.PROBLEM) }
}

@Composable
private fun ChordsLookCard(look: Look, actions: SettingsActions, draft: StageDraft) {
    // the size changes live in the pinned preview and only saves on release
    SettingsCard(stringResource(R.string.settings_chords_card), help = stringResource(R.string.settings_chords_show_help)) {
        // two buttons, like turn pages / scroll: the switch in the middle of the card wasn't found (user, 02/11)
        Text(stringResource(R.string.settings_chords_show), style = MaterialTheme.typography.bodyLarge)
        br.app.stagebook.ui.components.SegmentedChoice(
            listOf(br.app.stagebook.ui.components.Choice(SongProfile.CHORDS, R.string.editor_lyrics_chords), br.app.stagebook.ui.components.Choice(SongProfile.LYRICS, R.string.settings_lyrics_only), br.app.stagebook.ui.components.Choice(SongProfile.AUTO, R.string.settings_profile_auto)),
            look.profile, actions.onProfile, Modifier.settingsItem("profile"),
        )
        if (look.autoProfile) Text(stringResource(R.string.settings_profile_auto_detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (look.chords) {
            // the same order as the lyrics card: size, font and colour; the pinned preview above shows them (user, 01/11)
            Text(stringResource(R.string.settings_chords_size, (draft.chordScale * 100).roundToInt()), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = draft.chordScale,
                onValueChange = { draft.chordScale = it },
                onValueChangeFinished = { actions.onChordScale(draft.chordScale) },
                valueRange = Look.MIN_CHORD_SCALE..Look.MAX_CHORD_SCALE,
                steps = ((Look.MAX_CHORD_SCALE - Look.MIN_CHORD_SCALE) * 10).roundToInt() - 1,
                modifier = Modifier.settingsItem("chords_size"),
            )
            FontPicker(look.chordFont, actions.onChordFont, R.string.settings_font_chords, "font_chords")
            Text(stringResource(R.string.settings_chords_color), style = MaterialTheme.typography.bodyLarge)
            ColorSwatchRow(StagePalette.chord, look.chordColor, actions.onChordColor, Modifier.settingsItem("chords_color"))
            LegibilityWarnings(look)
        }
    }
}

/** Chord diagrams (only in the lyrics and chords profile), with a sample for the instrument. */
@Composable
private fun ChordShapesCard(look: Look, actions: SettingsActions) {
    if (look.chords) {
        SettingsCard(stringResource(R.string.settings_chord_shapes), help = stringResource(R.string.settings_instrument_help)) {
            InstrumentPicker(look.instrument, actions.onInstrument, "instrument")
            SwitchRow(stringResource(R.string.settings_chord_tap), look.chordTap, actions.onChordTap, Modifier.settingsItem("chord_tap"))
            // how the chord sounds when tapping "Play" on the diagram (T20); in essential mode there is no sound (T19)
            if (look.extrasOn) {
            Text(stringResource(R.string.settings_chord_play), style = MaterialTheme.typography.bodyLarge)
            br.app.stagebook.ui.components.SegmentedChoice(
                listOf(
                    br.app.stagebook.ui.components.Choice(br.app.stagebook.data.model.ChordPlayMode.ARPEGGIO, R.string.settings_chord_play_arpeggio),
                    br.app.stagebook.ui.components.Choice(br.app.stagebook.data.model.ChordPlayMode.CHORD, R.string.settings_chord_play_chord),
                    br.app.stagebook.ui.components.Choice(br.app.stagebook.data.model.ChordPlayMode.BOTH, R.string.settings_chord_play_both),
                ),
                look.chordPlay, actions.onChordPlay, Modifier.settingsItem("chord_play"),
            )
            }
            Text(stringResource(R.string.settings_chord_list), style = MaterialTheme.typography.bodyLarge)
            br.app.stagebook.ui.components.SegmentedChoice(
                listOf(br.app.stagebook.ui.components.Choice(ChordListPlace.NONE, R.string.settings_chord_list_none), br.app.stagebook.ui.components.Choice(ChordListPlace.TOP, R.string.settings_chord_list_top), br.app.stagebook.ui.components.Choice(ChordListPlace.BOTTOM, R.string.settings_chord_list_bottom)),
                look.chordList, actions.onChordList, Modifier.settingsItem("chord_list"),
            )
            InfoText(stringResource(R.string.settings_chord_list_help))
            // sample: G on the chosen instrument, as it shows on stage
            ChordDiagram(
                "G",
                look.instrument,
                remember(look.instrument) { Voicings.shapes("G", look.instrument, max = 1).firstOrNull() },
                remember { Voicings.keys("G").firstOrNull() },
                MaterialTheme.colorScheme.onSurface,
                Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

/** The instrument for chord diagrams, in a dropdown (acoustic and electric guitar show the same). */
@Composable
private fun InstrumentPicker(selected: Instrument, onSelect: (Instrument) -> Unit, id: String) {
    val names = mapOf(
        Instrument.ACOUSTIC_GUITAR to R.string.instrument_acoustic_guitar,
        Instrument.ELECTRIC_GUITAR to R.string.instrument_electric_guitar,
        Instrument.UKULELE to R.string.instrument_ukulele,
        Instrument.CAVAQUINHO to R.string.instrument_cavaquinho,
        Instrument.KEYBOARD to R.string.instrument_keyboard,
    )
    OptionDropdown(stringResource(R.string.settings_instrument), Instrument.entries, selected, onSelect, nameOf = { stringResource(names.getValue(it)) }, modifier = Modifier.settingsItem(id))
}

/** The stage font in a dropdown: the field and each option written in the font itself. */
@Composable
// each picker says whose font it is: Stage look has three (lyrics, chords, section titles), user 01/11
private fun FontPicker(selected: StageFont, onSelect: (StageFont) -> Unit, @StringRes label: Int, id: String) {
    val names = mapOf(
        StageFont.DEFAULT to R.string.font_default,
        StageFont.CONDENSED to R.string.font_condensed,
        StageFont.SERIF to R.string.font_serif,
        StageFont.MONO to R.string.font_mono,
    )
    OptionDropdown(
        stringResource(label),
        StageFont.entries,
        selected,
        onSelect,
        nameOf = { stringResource(names.getValue(it)) },
        modifier = Modifier.settingsItem(""+id+""),
        styleOf = { MaterialTheme.typography.titleMedium.copy(fontFamily = it.family) },
    )
}

/** The chord preview doesn't go over this size (large lyrics wouldn't fit the box). */

@Composable
private fun SectionsDetail(look: Look, actions: SettingsActions, draft: StageDraft) {
    SettingsCard(stringResource(R.string.settings_sections_look), help = stringResource(R.string.settings_sections_help)) {
        SwitchRow(stringResource(R.string.settings_show_sections), look.showSections, actions.onShowSections, Modifier.settingsItem("show_sections"))
        if (look.showSections) {
            // the same order as the lyrics card: size, font and colour; the pinned preview above shows them (user, 01/11)
            Text(stringResource(R.string.settings_sections_size, (draft.sectionScale * 100).roundToInt()), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = draft.sectionScale,
                onValueChange = { draft.sectionScale = it },
                onValueChangeFinished = { actions.onSectionScale(draft.sectionScale) },
                valueRange = Look.MIN_SECTION_SCALE..Look.MAX_SECTION_SCALE,
                steps = ((Look.MAX_SECTION_SCALE - Look.MIN_SECTION_SCALE) * 10).roundToInt() - 1,
                modifier = Modifier.settingsItem("sections_size"),
            )
            // their own font, like the lyrics and the chords (user, 01/11)
            FontPicker(look.sectionFont, actions.onSectionFont, R.string.settings_font_sections, "font_sections")
            Text(stringResource(R.string.settings_section_color), style = MaterialTheme.typography.bodyLarge)
            ColorSwatchRow(StagePalette.section, look.sectionColor, actions.onSectionColor, Modifier.settingsItem("section_color"))
        }
        SwitchRow(stringResource(R.string.settings_translate_sections), look.translateSections, actions.onTranslateSections, Modifier.settingsItem("translate_sections"), detail = stringResource(R.string.settings_translate_sections_help))
        LegibilityWarnings(look)
    }
}

/**
 * Pedal: two
 * cards in the order things are done. Connect: every pedal in one place, with its state, and how to add each kind.
 * Buttons: press one, see which it is and choose what it does; right below, the ones already set.
 */
@Composable
private fun PedalDetail(uiState: SettingsUiState, actions: SettingsActions) {
    // one card with MIDI in its title (user, 14/11): connect, then the buttons; the songs' MIDI output is its own card
    SettingsCard(stringResource(R.string.settings_pedal)) {
        PedalConnectContent(uiState, actions)
        Text(stringResource(R.string.settings_pedal_buttons), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        PedalButtonsContent(uiState, actions)
    }
    // the songs' MIDI is one of the extras (essential mode, T19): off, the card leaves too

}

/** Where the songs' MIDI goes (user, 07/11): one output for the whole app, USB or Bluetooth. */
@Composable
private fun MidiOutCard(look: Look, actions: SettingsActions) {
    SettingsCard(stringResource(R.string.settings_midi_out), help = stringResource(R.string.settings_midi_out_help)) {
        // the saved one stays in the list while it's away, so the choice doesn't look lost
        val saved = look.midiOut.takeIf { it.isNotEmpty() }?.let { br.app.stagebook.data.MidiOutput(it, look.midiOutName, false) }
        val options = listOf<br.app.stagebook.data.MidiOutput?>(null) + (actions.midiOutputs + listOfNotNull(saved)).distinctBy { it.key }
        val away = saved != null && actions.midiOutputs.none { it.key == saved.key }
        val awayName = stringResource(R.string.settings_midi_out_away, look.midiOutName)
        val none = stringResource(R.string.settings_midi_out_none)
        OptionDropdown(
            stringResource(R.string.settings_midi_out_device), options, options.firstOrNull { it?.key == look.midiOut }, actions.onMidiOut,
            { o -> when { o == null -> none; away && o.key == saved.key -> awayName; else -> o.name } },
            Modifier.fillMaxWidth().settingsItem("midi_out"),
            onOpen = actions.onMidiOutputsOpen,
        )
        // a Bluetooth device only shows up once connected, in the card above: say where, when none is listed
        if (actions.midiOutputs.none { it.bluetooth }) {
            // the pedal and MIDI connection lives in Turn the page: a link takes there (user, 22/11, the output moved out of it)
            br.app.stagebook.ui.components.SettingsLinkText(stringResource(R.string.settings_midi_out_find_bt), stringResource(R.string.settings_pedal_connect), SettingsSection.PAGE, Modifier.settingsItem("midi_out"), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ColumnScope.PedalConnectContent(uiState: SettingsUiState, actions: SettingsActions) {
    val look = uiState.look
    val midi = uiState.midi
    Column(Modifier.settingsItem("pedal_connect"), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(R.string.settings_pedal_connect), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        val btMidiOn = midi.connected.any { it.bluetooth }
        val usb = midi.connected.filter { !it.bluetooth }
        val any = look.pedalName.isNotEmpty() || look.midiBtAddress.isNotEmpty() || usb.isNotEmpty()
        if (!any) Text(stringResource(R.string.settings_pedal_nothing), style = MaterialTheme.typography.bodyLarge)
        if (look.pedalName.isNotEmpty()) {
            PedalStatusRow(look.pedalName, stringResource(R.string.settings_pedal_kind_bt), uiState.pedalConnected)
        }
        if (look.midiBtAddress.isNotEmpty()) {
            PedalStatusRow(look.midiBtName, stringResource(R.string.settings_pedal_kind_midi_bt), btMidiOn, onForget = actions.onMidiForget)
        }
        usb.forEach { d -> PedalStatusRow(d.name, stringResource(R.string.settings_pedal_kind_midi_usb), true) }
        // the ways to add a pedal stacked as one list: two 56 dp buttons with no background, apart by the card's gap,
        // left a blank band between them (S26 and Chuwi, 07/11)
        Column {
            ActionButton(
                stringResource(R.string.settings_pedal_add_common), actions.onPairPedal, Modifier.fillMaxWidth().settingsItem("pedal_common"),
                icon = AppIcons.Bluetooth, tone = ButtonTone.Tonal, minHeight = Sizes.touch,
            )
            if (midi.supported) {
                ActionButton(
                    stringResource(if (midi.scanning) R.string.settings_midi_scanning else R.string.settings_pedal_add_midi),
                    actions.onMidiScan,
                    Modifier.fillMaxWidth().settingsItem("pedal_midi"),
                    icon = AppIcons.Pedal,
                    tone = ButtonTone.Tonal,
                    enabled = !midi.scanning,
                    minHeight = Sizes.touch,
                )
            }
        }
        if (midi.supported) {
            if (midi.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
            midi.found.forEach { f ->
                SongListItem(title = f.name, subtitle = stringResource(R.string.settings_midi_choose), onClick = { actions.onMidiChoose(f) })
            }
            when {
                midi.bluetoothOff -> br.app.stagebook.ui.components.StatusNote(stringResource(R.string.settings_midi_bt_off), br.app.stagebook.ui.components.StatusTone.PROBLEM)
                midi.searched && !midi.scanning && midi.found.isEmpty() ->
                    br.app.stagebook.ui.components.StatusNote(stringResource(R.string.settings_midi_found_none), br.app.stagebook.ui.components.StatusTone.PROBLEM)
            }
        }
        HelpTip(stringResource(R.string.settings_pedal_kinds_help), label = stringResource(R.string.settings_pedal_kinds_label))
        if (midi.supported) {
            SwitchRow(stringResource(R.string.settings_midi_usb_switch), look.midiUsb, actions.onMidiUsb, Modifier.settingsItem("midi_usb"))
            HelpTip(stringResource(R.string.settings_midi_usb_help), label = stringResource(R.string.settings_midi_usb_about))
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Text(stringResource(R.string.settings_midi_location), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(stringResource(R.string.settings_midi_unsupported), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A pedal and its state: name and kind, connected (accent) or not (with what happens next), and Forget when it applies. */
@Composable
private fun PedalStatusRow(name: String, kind: String, on: Boolean, onForget: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Column(Modifier.weight(1f)) {
            Text(if (name.isBlank()) kind else "$name · $kind", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(if (on) R.string.settings_pedal_state_on else R.string.settings_pedal_state_off),
                style = MaterialTheme.typography.bodyMedium,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onForget != null) TextButton(onClick = onForget) { Text(stringResource(R.string.settings_pedal_forget)) }
    }
}

@Composable
private fun ColumnScope.PedalButtonsContent(uiState: SettingsUiState, actions: SettingsActions) {
    val keys = uiState.look.pedalKeys
    Column(Modifier.settingsItem("pedal_buttons"), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val key = uiState.lastKey
        // first the button you pressed, then what it does: before pressing, the choice had no button to belong to
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (key == null) {
                    Text(stringResource(R.string.settings_pedal_press), style = MaterialTheme.typography.bodyLarge)
                } else {
                    val from = key.device.ifEmpty { stringResource(R.string.settings_pedal_from_tablet) }
                    Text(
                        stringResource(R.string.settings_pedal_pressed, pedalKeyName(key)) + " · " + from,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    // the button pressed can be set to another stage command
                    PedalActionPicker(key.action, uiState.look.playerMode, { actions.onPedalAction(key.keyCode, it) })
                }
            }
        }
        // every button of the pedal pressed here, with what it does: the ones left as they come too, marked "default"
        // (the list used to show only the changed ones, and the user asked where the others' commands were, 01/11)
        Text(stringResource(R.string.settings_pedal_done), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val listed = (uiState.look.pedalSeen + keys.keys).distinct()
        if (listed.isEmpty()) {
            Text(stringResource(R.string.settings_pedal_done_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            // one group per pedal, the connected one first: with two pedals the list mixed both (user, 01/11). MIDI
            // codes are always the MIDI pedal's and keys the regular Bluetooth pedal's, so the saved list is enough
            val look = uiState.look
            val (midiCodes, keyCodes) = listed.partition(MidiCode::isMidi)
            val midiName = uiState.midi.connected.firstOrNull()?.name ?: look.midiBtName
            val groups = listOf(
                PedalGroup(look.pedalName.ifEmpty { stringResource(R.string.settings_pedal_kind_bt) }, uiState.pedalConnected, keyCodes),
                // USB and Bluetooth MIDI read the same way (one group); with none connected and no saved Bluetooth one,
                // the buttons came from a USB pedal
                PedalGroup(
                    midiName.ifEmpty { stringResource(if (look.midiBtAddress.isNotEmpty()) R.string.settings_pedal_kind_midi_bt else R.string.settings_pedal_kind_midi_usb) },
                    uiState.midi.connected.isNotEmpty(),
                    midiCodes,
                ),
            ).filter { it.codes.isNotEmpty() }.sortedByDescending { it.on }
            groups.forEach { g -> PedalKeyGroup(g, keys, actions, showName = groups.size > 1 || !g.on, playerMode = look.playerMode) }
        }
    }
}

private data class PedalGroup(val name: String, val on: Boolean, val codes: List<Int>)

/** A pedal's buttons with what each does; a pedal that isn't connected shows faded, still editable. */
@Composable
private fun PedalKeyGroup(g: PedalGroup, keys: Map<Int, PedalAction>, actions: SettingsActions, showName: Boolean, playerMode: Boolean) {
    // a button listed once stayed for good, even from a pedal that was sold: it can be taken off the list
    var forgetting by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().alpha(if (g.on) 1f else 0.6f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (showName) {
            Text(
                stringResource(if (g.on) R.string.settings_pedal_group_on else R.string.settings_pedal_group_off, g.name),
                style = MaterialTheme.typography.titleSmall,
                color = if (g.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        g.codes.forEach { code ->
            val custom = keys[code]
            PedalKeyRow(
                pedalKeyName(code) + if (custom == null) " · " + stringResource(R.string.settings_pedal_default) else "",
                custom ?: PedalAction.default(code),
                { actions.onPedalAction(code, it) },
                playerMode,
                onRemove = if (custom != null) ({ actions.onPedalAction(code, PedalAction.default(code)) }) else null,
                onForget = { forgetting = code },
            )
        }
        forgetting?.let { code ->
            ConfirmDialog(
                stringResource(R.string.settings_pedal_key_forget_ask),
                stringResource(R.string.settings_pedal_forget),
                onConfirm = { actions.onPedalForget(code) },
                onDismiss = { forgetting = null },
                destructive = false,   // nothing is lost for good: the button comes back when pressed
            )
        }
        val changed = g.codes.filter { it in keys }
        if (changed.isNotEmpty()) {
            ActionButton(
                pluralStringResource(R.plurals.settings_pedal_reset, changed.size, changed.size),
                { changed.forEach { actions.onPedalAction(it, PedalAction.default(it)) } },
                icon = AppIcons.Undo,
                tone = ButtonTone.Tonal,
            )
        }
    }
}

@Composable
// the same name in "Last button" and in the list of custom buttons
private fun pedalKeyName(key: PedalKeyUi): String = if (key.keyCode != 0) pedalKeyName(key.keyCode) else key.name

private val PEDAL_KEY_NAMES = mapOf(
    KeyEvent.KEYCODE_PAGE_DOWN to "Page Down", KeyEvent.KEYCODE_PAGE_UP to "Page Up",
    KeyEvent.KEYCODE_DPAD_DOWN to "↓", KeyEvent.KEYCODE_DPAD_UP to "↑", KeyEvent.KEYCODE_DPAD_LEFT to "←", KeyEvent.KEYCODE_DPAD_RIGHT to "→",
    KeyEvent.KEYCODE_SPACE to "Space", KeyEvent.KEYCODE_ENTER to "Enter",
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play/Pause", KeyEvent.KEYCODE_MEDIA_NEXT to "Next", KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Previous",
    KeyEvent.KEYCODE_VOLUME_UP to "Volume +", KeyEvent.KEYCODE_VOLUME_DOWN to "Volume −",
)

/** Button name: the key as printed on keyboards (Page Down), Android's name for the rest, or the MIDI message. */
@Composable
private fun pedalKeyName(code: Int): String {
    if (!MidiCode.isMidi(code)) {
        // key with no name known to Android: only the number
        // the keys page-turner pedals send, named as printed on keyboards (and the same on every Android)
        PEDAL_KEY_NAMES[code]?.let { return it }
        val name = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
        // PAGE_DOWN → "Page Down": the name printed on keyboards, not Android's constant
        return name.toIntOrNull()?.let { stringResource(R.string.pedal_key_code, it) }
            ?: name.split('_').joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase() } }
    }
    val n = MidiCode.number(code)
    val ch = MidiCode.channel(code)
    return when (MidiCode.kind(code)) {
        MidiCode.Kind.CC -> MidiCode.value(code)?.let { stringResource(R.string.midi_cc_value, n, it, ch) } ?: stringResource(R.string.midi_cc, n, ch)
        MidiCode.Kind.NOTE -> stringResource(R.string.midi_note, n, ch)
        MidiCode.Kind.PROGRAM -> stringResource(R.string.midi_program, n, ch)
    }
}

@Composable
private fun pedalActionLabel(a: PedalAction): String = stringResource(
    when (a) {
        PedalAction.NEXT -> R.string.settings_pedal_cmd_next
        PedalAction.PREVIOUS -> R.string.settings_pedal_cmd_previous
        PedalAction.NEXT_SONG -> R.string.settings_pedal_cmd_next_song
        PedalAction.PREVIOUS_SONG -> R.string.settings_pedal_cmd_previous_song
        PedalAction.PLAY_PAUSE -> R.string.settings_pedal_cmd_play_pause
        PedalAction.OPEN_SETLIST -> R.string.settings_pedal_cmd_setlist
        PedalAction.NONE -> R.string.settings_pedal_cmd_none
    },
)

@Composable
private fun PedalKeyRow(name: String, action: PedalAction, onSelect: (PedalAction) -> Unit, playerMode: Boolean, onRemove: (() -> Unit)?, onForget: () -> Unit) {
    // a choice field per button (like the button test above): the key or MIDI message is the label, the command is
    // the value, so it's visible that it can be changed; × resets that button to default, and the circle takes the
    // button off the list
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OptionDropdown(name, pedalActions(playerMode, action), action, onSelect, nameOf = { pedalActionLabel(it) }, modifier = Modifier.weight(1f))
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(AppIcons.Close, contentDescription = stringResource(R.string.settings_pedal_key_reset, name)) }
        IconButton(onClick = onForget) { Icon(AppIcons.RemoveCircle, contentDescription = stringResource(R.string.settings_pedal_key_forget)) }
    }
}

/** Picking the button's command (dropdown, fits on phones too). */
@Composable
private fun PedalActionPicker(selected: PedalAction, playerMode: Boolean, onSelect: (PedalAction) -> Unit) =
    OptionDropdown(stringResource(R.string.settings_pedal_command), pedalActions(playerMode, selected), selected, onSelect, nameOf = { pedalActionLabel(it) })

/** The commands a button can take: Play/Pause only with the player on (or when the button already has it, so it still shows). */
internal fun pedalActions(playerMode: Boolean, current: PedalAction): List<PedalAction> =
    PedalAction.entries.filter { it != PedalAction.PLAY_PAUSE || playerMode || it == current }

/** Import sites: the first in each list is the default (where the importer opens); you can remove and add. */
@Composable
private fun ImportSitesDetail(look: Look, actions: SettingsActions) {
    // only the list for the user's profile: chord sites with lyrics and chords, lyrics sites with lyrics only (the
    // importer opens the profile's default; the other list would just be noise)
    // the automatic profile imports both kinds (the importer asks which), so it shows both lists
    val kinds = if (look.autoProfile) listOf(SiteKind.CHORDS, SiteKind.LYRICS) else listOf(look.siteKind)
    kinds.forEach { kind ->
        SiteListCard(stringResource(if (kind == SiteKind.CHORDS) R.string.settings_chord_sites else R.string.settings_lyric_sites), look.sites(kind), if (kind == SiteKind.CHORDS) "sites_chords" else "sites_lyrics") { actions.onSites(kind, it) }
    }
    // PDF scores are for every profile (the + menu's "PDFs from sites" opens on the first)
    SiteListCard(stringResource(R.string.settings_pdf_sites), look.sites(SiteKind.PDF), "sites_pdf") { actions.onSites(SiteKind.PDF, it) }
}

@Composable
private fun SiteListCard(title: String, sites: List<ImportSite>, id: String, onChange: (List<ImportSite>) -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    SettingsCard(title, help = stringResource(R.string.settings_sites_help)) {
        Column(Modifier.settingsItem(id), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        sites.forEachIndexed { i, site ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                // the default is the first one: picking another moves it to the top
                RadioButton(selected = i == 0, onClick = { onChange(listOf(site) + (sites - site)) })
                Column(Modifier.weight(1f)) {
                    Text(site.name, style = MaterialTheme.typography.bodyLarge)
                    Text(site.url.removePrefix("https://").removePrefix("www.").trimEnd('/'), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (sites.size > 1) {
                    IconButton(onClick = { onChange(sites - site) }) { Icon(AppIcons.Close, stringResource(R.string.settings_site_remove, site.name)) }
                }
            }
        }
        ActionButton(stringResource(R.string.settings_site_add), { adding = true }, icon = AppIcons.Add, tone = ButtonTone.Tonal)
        }
    }
    if (adding) {
        SiteDialog(onDone = { s -> adding = false; if (sites.none { it.url == s.url }) onChange(sites + s) }, onDismiss = { adding = false })
    }
}

/** Adding a site: address (the name comes from the domain if left blank). */
@Composable
private fun SiteDialog(onDone: (ImportSite) -> Unit, onDismiss: () -> Unit) {
    var address by rememberSaveable { mutableStateOf("") }
    val url = ImportSiteRules.normalize(address)
    br.app.stagebook.ui.components.FollowBusyWhile()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_site_add)) },
        text = {
            br.app.stagebook.ui.components.WithOwnKeyboard {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.trim() },
                    singleLine = true,
                    placeholder = { Text("www.site.com") },
                    isError = address.isNotEmpty() && url == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = MaterialTheme.shapes.small,
                )
            }
        },
        confirmButton = { TextButton(onClick = { url?.let { onDone(ImportSite(ImportSiteRules.nameOf(it), it)) } }, enabled = url != null) { Text(stringResource(R.string.settings_site_add_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Essential mode (T19): one switch for everything and one for each part; touching a part leaves essential mode. */
@Composable
private fun EssentialDetail(look: Look, actions: SettingsActions) {
    SettingsCard(stringResource(R.string.essential_title), help = stringResource(R.string.essential_help)) {
        SwitchRow(stringResource(R.string.essential_switch), look.essential, actions.onEssential, Modifier.settingsItem("essential"), detail = stringResource(R.string.essential_keeps))
    }
    SettingsCard(stringResource(R.string.essential_parts)) {
        SwitchRow(stringResource(R.string.essential_band), look.bandOn, actions.onBandOn, Modifier.settingsItem("essential_band"), detail = stringResource(R.string.essential_band_detail))
        SwitchRow(stringResource(R.string.essential_internet), look.internetOn, actions.onInternetOn, Modifier.settingsItem("essential_internet"), detail = stringResource(R.string.essential_internet_detail))
        SwitchRow(stringResource(R.string.essential_player), look.playerMode, actions.onPlayerMode, Modifier.settingsItem("essential_player"), detail = stringResource(R.string.essential_player_detail))
        SwitchRow(stringResource(R.string.essential_extras), look.extrasOn, actions.onExtrasOn, Modifier.settingsItem("essential_extras"), detail = stringResource(R.string.essential_extras_detail))
    }
}

/**
 * Player: the section only shows when it's on; it's turned on and off only in Essential mode (user's request, 29/10).
 */
@Composable
private fun PlayerDetail(look: Look, actions: SettingsActions) {
    // "USB output", not "Player" again under the screen's own title
    SettingsCard(stringResource(R.string.settings_usb_card), help = stringResource(R.string.settings_player_mode_help)) {
        UsbRequirements()
        // for devices where the direct way gets no sound: through Android, as other music apps (user, 02/11). With an
        // interface plugged in, the switch is that interface's way on this device (user, 09/11)
        val usb = actions.usb
        SwitchRow(stringResource(R.string.usb_via_android), usb.androidOr(look.usbViaAndroid), actions.onUsbViaAndroid, Modifier.settingsItem("usb_via_android"), detail = stringResource(R.string.usb_via_android_detail))
        when {
            usb.name.isEmpty() -> Unit
            usb.auto -> StatusNote(stringResource(if (usb.android) R.string.usb_route_auto_android else R.string.usb_route_auto_engine, usb.name), StatusTone.INFO)
            usb.remembered -> StatusNote(stringResource(R.string.usb_route_saved, usb.name), StatusTone.INFO)
        }
        // the interface charges the device: some behave worse on the engine that way (user, 06/11)
        if (usb.powered) StatusNote(stringResource(R.string.usb_power_warning), StatusTone.PROBLEM)
    }
    TrackEndsCard(look, actions)
    // the play card of the Android settings (battery, USB routing) is the player's too
    AdvancedPlayCard(actions.advanced, actions.onTweak, actions.onBatteryFree)
    // no mixer here (user, 02/11): nothing plays in Settings (leaving the stage stops the song), so it could never be
    // adjusted by ear; the mixer and EQ are on the stage, over the playing song
    Text(stringResource(R.string.mixer_listen_on_stage), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** How the backing track starts and stops (user, 22/11): its silence at the start skipped, and a fade when it stops. */
@Composable
private fun TrackEndsCard(look: Look, actions: SettingsActions) {
    SettingsCard(stringResource(R.string.track_ends_title)) {
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        val seconds = remember(locale) { java.text.NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 } }
        val choices = br.app.stagebook.domain.TrackEnds.FADES_MS
        OptionDropdown(
            stringResource(R.string.stop_fade), choices, look.stopFadeMs.takeIf { it in choices } ?: 0, actions.onStopFade,
            nameOf = { if (it == 0) stringResource(R.string.stop_fade_none) else stringResource(R.string.stop_fade_seconds, seconds.format(it / 1000.0)) },
            modifier = Modifier.settingsItem("stop_fade"),
        )
        InfoText(stringResource(R.string.stop_fade_detail))
        SwitchRow(stringResource(R.string.trim_silence), look.trimSilence, actions.onTrimSilence, Modifier.settingsItem("trim_silence"), detail = stringResource(R.string.trim_silence_detail))
        // the stage's track button: stop (back to the start) by default; pausing is a choice (user, 31/10). With the
        // track's start and stop, not with the show (user, 22/11)
        SwitchRow(stringResource(R.string.settings_track_stops), look.trackStops, actions.onTrackStops, Modifier.settingsItem("track_stops"), detail = stringResource(R.string.settings_track_stops_detail))
    }
}

@Composable
private fun eqLabel(hz: Int) =
    if (hz < 1000) stringResource(R.string.eq_hz, hz) else stringResource(R.string.eq_khz, (hz / 1000f).toString().removeSuffix(".0"))

// USB output requirements: hidden, in the same bubble as the other explanations
@Composable
private fun UsbRequirements() = HelpTip(
    stringResource(R.string.settings_player_requirements_text),
    label = stringResource(R.string.settings_player_requirements),
)

/**
 * The mixer while a fader is dragged: shown at once, saved at most every [MIXER_SAVE_MS] with the latest value. Each
 * drag event saved the whole library and recomposed every screen reading it (audit 01/11); the sound still follows
 * the drag, a few times a second. A change from elsewhere (back to the global mixer) shows as soon as nothing waits.
 */
@Composable
internal fun rememberMixerDraft(mixer: MixerConfig, onMixer: (MixerConfig) -> Unit): Pair<MixerConfig, (MixerConfig) -> Unit> {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val save by androidx.compose.runtime.rememberUpdatedState(onMixer)
    val draft = remember { mutableStateOf<MixerConfig?>(null) }
    val saving = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    LaunchedEffect(mixer) { if (saving[0]?.isActive != true) draft.value = null }
    val set: (MixerConfig) -> Unit = remember {
        { m ->
            draft.value = m
            if (saving[0]?.isActive != true) {
                saving[0] = scope.launch {
                    kotlinx.coroutines.delay(MIXER_SAVE_MS)
                    draft.value?.let(save)
                }
            }
        }
    }
    return (draft.value ?: mixer) to set
}

internal const val MIXER_SAVE_MS = 150L

@Composable
internal fun MixerCard(
    mixer: MixerConfig,
    onMixer: (MixerConfig) -> Unit,
    levels: () -> MixerLevels,   // read only when drawing the meters
    monitoring: Boolean,
    onMonitoring: (Boolean) -> Unit,
    monitorSwitch: Boolean = true,   // false: the caller shows "See live levels" itself (song mixer on the global one)
) {
    // also opened over the stage, with the song playing (user, 31/10: from Settings the track stopped)
    var editing by rememberSaveable { mutableIntStateOf(-1) }   // channel being edited (the first of the pair); -1 = none
    SettingsCard(stringResource(R.string.mixer_title), help = stringResource(R.string.mixer_help) + "\n\n" + stringResource(R.string.mixer_routes_help)) {
        // no channel count to pick (user, 02/11): the mixer shows as many channels as the widest track played so far
        // (StagePlayer grows it when a track loads)
        if (monitorSwitch) SwitchRow(stringResource(R.string.mixer_monitor), monitoring, onMonitoring)
        // which output the shown routing belongs to (the one in use or the last used)
        Text(
            if (mixer.output.unread) stringResource(R.string.mixer_now_unread, mixer.output.label())
            else pluralStringResource(R.plurals.mixer_now_output, mixer.output.count, mixer.output.label(), mixer.output.count),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.lockedDim(),
        )
        val groups = mixer.groups()
        // phone: one channel per row, horizontal fader; tablet: narrow strips side by side, vertical fader (like a
        // mixing desk)
        BoxWithConstraints {
            val upright = maxWidth >= 600.dp
            val columns = if (upright) (maxWidth / 150.dp).toInt().coerceIn(4, MixerConfig.MAX) else 1
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                groups.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        row.forEach { g ->
                            MixerStrip(
                                first = g.first,
                                strip = mixer.strip(g.first),
                                pair = g.count() == 2,
                                onChange = { s -> onMixer(mixer.withStrip(g.first) { s }) },
                                onEdit = { editing = g.first },
                                output = mixer.outputOf(g.first),
                                outputs = mixer.output,
                                meters = { levels().meters },
                                showMeters = monitoring,
                                modifier = Modifier.weight(1f),
                                upright = upright,
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        groups.firstOrNull { it.first == editing }?.let { g ->
            MixerChannelEditor(
                first = g.first,
                strip = mixer.strip(g.first),
                pair = g.count() == 2,
                canPair = g.first % 2 == 0 && g.first + 1 < mixer.channels,
                output = mixer.outputOf(g.first),
                outputs = mixer.output,
                onChange = { s -> onMixer(mixer.withStrip(g.first) { s }) },
                onOutput = { o -> onMixer(mixer.withOutput(g.first, o)) },
                onDismiss = { editing = -1 },
            )
        }
    }
}

@Composable
internal fun EqCard(mixer: MixerConfig, onMixer: (MixerConfig) -> Unit, levels: () -> MixerLevels, monitoring: Boolean) {
    SettingsCard(stringResource(R.string.eq_title), help = stringResource(R.string.eq_help)) {
        // the curve stays editable with no channel on it: the hint says what makes it count
        if (!mixer.eqOn) Text(stringResource(R.string.eq_no_channel), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val setBand = { i: Int, v: Float ->
            onMixer(mixer.copy(eqDb = List(MixerConfig.EQ_BANDS) { k -> if (k == i) (v * 2).roundToInt() / 2f else mixer.eqDb.getOrElse(k) { 0f } }))
        }
        val range = -MixerConfig.EQ_RANGE_DB..MixerConfig.EQ_RANGE_DB
        // vertical faders side by side (phone and tablet), like a graphic EQ, with the live spectrum behind (with the
        // EQ curve added: the engine measures before the EQ). Each fader centered in its fifth.
        val response = remember(mixer.eqDb, mixer.eqOn) {
            if (mixer.eqOn) Spectrum.eqResponseDb(mixer.eqDb) else FloatArray(Spectrum.BINS)
        }
        Box(Modifier.fillMaxWidth()) {
            SpectrumView(
                { levels().spectrumDb.mapIndexed { b, v -> if (v <= Spectrum.FLOOR_DB) v else v + response[b] } },
                active = { monitoring && levels().live },
                modifier = Modifier.matchParentSize().padding(vertical = Spacing.l),
            )
            Row(Modifier.fillMaxWidth()) {
                MixerConfig.EQ_FREQ.forEachIndexed { i, hz ->
                    val db = mixer.eqDb.getOrElse(i) { 0f }
                    // read-only: the faders dim, the live spectrum behind keeps its colour
                    Column(
                        Modifier.weight(1f).lockedDim(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(stringResource(R.string.mixer_db, db), style = MaterialTheme.typography.labelLarge)
                        VerticalFader(db, { setBand(i, it) }, valueRange = range)
                        Text(eqLabel(hz), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        ActionButton(stringResource(R.string.eq_reset), onClick = { onMixer(mixer.copy(eqDb = List(MixerConfig.EQ_BANDS) { 0f })) },
            icon = AppIcons.Undo, tone = ButtonTone.Tonal, modifier = Modifier.lockedDim())
    }
}

@Composable
private fun languageLabel(l: AppLanguage): String = stringResource(
    when (l) {
        AppLanguage.SYSTEM -> R.string.language_system
        AppLanguage.PT -> R.string.language_pt
        AppLanguage.EN -> R.string.language_en
    },
)

@Composable
private fun LanguageDetail(selected: AppLanguage, actions: SettingsActions) {
    SettingsCard(stringResource(R.string.settings_language)) {
        Column(Modifier.settingsItem("language"), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // the steps are in the translation guide on the web (it pointed to About, the screen it was already on)
        val uri = androidx.compose.ui.platform.LocalUriHandler.current
        val guide = stringResource(R.string.translate_url)
        br.app.stagebook.ui.components.LinkText(
            stringResource(R.string.settings_language_help), stringResource(R.string.settings_translate_guide),
            { runCatching { uri.openUri(guide) } },
        )
        OptionDropdown(stringResource(R.string.settings_language), Languages.available, selected, actions.onLanguage, nameOf = { languageLabel(it) })
        }
    }
}

/** Metronome (the stage only has BPM and play): count-in, sound, edge glow and its color. */
@Composable
private fun MetronomeDetail(look: Look, actions: SettingsActions) {
    fun set(count: Boolean = look.metroCount, sound: Boolean = look.metroSound, glow: Boolean = look.metroGlow, color: Int = look.metroGlowColor) =
        actions.onMetronome(count, sound, glow, color)
    SettingsCard(stringResource(R.string.metro_title), help = stringResource(R.string.metro_help)) {
        SwitchRow(stringResource(R.string.metro_shown), look.metroShown, actions.onMetronomeShown, Modifier.settingsItem("metro_shown"))
        if (!look.metroShown) return@SettingsCard
        SwitchRow(stringResource(R.string.metro_count), look.metroCount, { set(count = it) }, Modifier.settingsItem("metro_count"))
        SwitchRow(stringResource(R.string.metro_sound), look.metroSound, { set(sound = it) }, Modifier.settingsItem("metro_sound"))
        if (look.metroSound) {
            // the click's volume, in steps of 10 (user, 07/11); saved when the finger lifts
            var level by remember(look.metroVolume) { mutableFloatStateOf(look.metroVolume.toFloat()) }
            Text(stringResource(R.string.metro_volume, level.roundToInt()), style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = level,
                onValueChange = { level = it },
                onValueChangeFinished = { actions.onMetronomeVolume(level.roundToInt()) },
                valueRange = 0f..br.app.stagebook.domain.MetronomeClick.FULL_VOLUME.toFloat(),
                steps = 9,
                modifier = Modifier.settingsItem("metro_volume"),
            )
        }
        // the drummer hears it through the desk: a USB output (user, 02/11); only with the player on
        if (look.metroSound && look.playerMode) {
            val outputs = look.mixer.output
            val options = br.app.stagebook.domain.MetronomeOut.options(outputs)
            val chosen = br.app.stagebook.domain.MetronomeOut(look.metroUsbOut, look.metroUsbPair).takeIf { it in options } ?: br.app.stagebook.domain.MetronomeOut.DEVICE
            OptionDropdown(
                // a test playing stops when the output changes (user, 10/11): it kept clicking on the old one
                stringResource(R.string.metro_out), options, chosen, { if (it != chosen && actions.clickTesting) actions.onClickTestStop(); actions.onMetronomeOut(it) },
                { o -> if (o.device) stringResource(R.string.metro_out_device) else outputs.label() + " · " + br.app.stagebook.ui.components.outputName(o.out, o.pair, outputs) },
                enabledOf = { !it.device || actions.clickApart },
                onOpen = actions.onMetronomeMenu,
                modifier = Modifier.settingsItem("metro_out"),
            )
            if (chosen.device) Text(stringResource(R.string.metro_out_device_order), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!actions.clickApart) Text(stringResource(R.string.metro_out_together), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // a new interface on the cable: its outputs are read right here, with no trip to the stage (user, 10/11)
            if (outputs.unread) androidx.compose.runtime.LaunchedEffect(outputs.key) { actions.onReadInterface() }
            if (outputs.unread) Text(stringResource(R.string.metro_out_reading, outputs.label()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (options.size == 1) Text(stringResource(R.string.metro_out_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (look.metroSound) MetronomeTestButton(actions.clickTesting, actions.onClickTest, actions.onClickTestStop, Modifier.settingsItem("metro_test"))
        SwitchRow(stringResource(R.string.metro_glow), look.metroGlow, { set(glow = it) }, Modifier.settingsItem("metro_glow"))
        if (look.metroGlow) {
            Text(stringResource(R.string.metro_glow_color), style = MaterialTheme.typography.bodyLarge)
            ColorSwatchRow(br.app.stagebook.ui.theme.StagePalette.glow, look.metroGlowColor, { set(color = it) }, Modifier.settingsItem("metro_glow_color"))
        }
    }
}

/** Hear the click with the chosen output and volume; it stops when this leaves the screen. */
@Composable
internal fun MetronomeTestButton(playing: Boolean, onToggle: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onStop() } }
    ActionButton(
        stringResource(if (playing) R.string.settings_metronome_test_stop else R.string.settings_metronome_test), onToggle,
        Modifier.fillMaxWidth().then(modifier), icon = if (playing) AppIcons.Stop else AppIcons.Play, tone = ButtonTone.Tonal,
    )
}

/** Telling OBS and others what's playing (T23), a stage extra (T19); it moved from the Screen item to the band's (01/11). */
@Composable
private fun AnnounceCard(look: Look, actions: SettingsActions) {
    if (look.extrasOn) SettingsCard(stringResource(R.string.announce_title), help = stringResource(R.string.announce_help)) {
        SwitchRow(stringResource(R.string.announce_switch), look.announce, actions.onAnnounce, Modifier.settingsItem("announce"))
    }
}

/**
 * A second screen (HDMI, wireless display) beside Now Playing (user, 22/11): what it shows while the stage is open. It
 * follows the stage's page; the stage stays on the tablet. A stage extra (T19).
 */
@Composable
private fun ExternalScreenCard(look: Look, actions: SettingsActions) {
    if (!look.extrasOn) return
    val names = mapOf(
        br.app.stagebook.data.model.ExternalShow.OFF to R.string.external_off,
        br.app.stagebook.data.model.ExternalShow.LYRICS to R.string.external_lyrics,
        br.app.stagebook.data.model.ExternalShow.CHORDS to R.string.external_chords,
        br.app.stagebook.data.model.ExternalShow.PDF to R.string.external_pdf,
    )
    SettingsCard(stringResource(R.string.external_title), help = stringResource(R.string.external_help)) {
        OptionDropdown(
            stringResource(R.string.external_show), br.app.stagebook.data.model.ExternalShow.entries, look.externalShow, actions.onExternalShow,
            nameOf = { stringResource(names.getValue(it)) }, modifier = Modifier.settingsItem("external_show"),
        )
        // Nothing: Android mirrors the tablet, so what the TV shows (the PDF, the stage closed) isn't the app's to choose
        if (look.externalShow != br.app.stagebook.data.model.ExternalShow.OFF) {
            InfoText(stringResource(R.string.external_detail))
            val idleNames = mapOf(
                br.app.stagebook.data.model.ExternalIdle.LOGO to R.string.external_idle_logo,
                br.app.stagebook.data.model.ExternalIdle.BLACK to R.string.external_idle_black,
                br.app.stagebook.data.model.ExternalIdle.IMAGE to R.string.external_idle_image,
            )
            OptionDropdown(
                stringResource(R.string.external_idle), br.app.stagebook.data.model.ExternalIdle.entries, look.externalIdle, actions.onExternalIdle,
                nameOf = { stringResource(idleNames.getValue(it)) }, modifier = Modifier.settingsItem("external_idle"),
            )
            if (look.externalIdle == br.app.stagebook.data.model.ExternalIdle.IMAGE) {
                ActionButton(stringResource(R.string.external_image_change), { actions.onExternalIdle(br.app.stagebook.data.model.ExternalIdle.IMAGE) }, icon = AppIcons.Image, tone = ButtonTone.Tonal)
            }
        }
    }
}

/**
 * What was played (user, 22/11: "an option in Options, in the library"): how much there is, and the way into the report,
 * a screen of its own with the period and the spreadsheet (user, 23/11).
 */
@Composable
private fun HistoryCard(uiState: SettingsUiState, actions: SettingsActions) {
    SettingsCard(stringResource(R.string.history_title)) {
        InfoText(
            if (uiState.playedSongs == 0) stringResource(R.string.history_empty)
            else pluralStringResource(R.plurals.history_summary, uiState.playedSongs, uiState.playedSongs) + " " +
                pluralStringResource(R.plurals.history_days, uiState.playedDays, uiState.playedDays),
        )
        if (uiState.playedSongs > 0) {
            ActionButton(stringResource(R.string.history_open), actions.onOpenHistory, Modifier.settingsItem("history"), icon = AppIcons.QueueMusic, tone = ButtonTone.Tonal)
        }
    }
}

/** Completes artist, year, BPM and length in the whole library, at each service's pace (user, 22/11). */
@Composable
private fun EnrichCard(uiState: SettingsUiState, actions: SettingsActions) {
    if (!uiState.look.internetOn) return   // essential mode (T19): no lookups, no card
    val e = uiState.enrich
    SettingsCard(stringResource(R.string.enrich_title)) {
        // running: the count on its own line, in figures of one width, and the note below it, so the card never changes
        // height as the number grows (user, 22/11: the line broke at 10 and everything under it jumped)
        if (e.running) {
            Text(
                stringResource(if (e.again) R.string.enrich_running_again else R.string.enrich_running, e.done, e.total),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
                modifier = Modifier.testTag(ENRICH_STATUS_TAG),
            )
            InfoText(stringResource(R.string.enrich_leave))
        } else {
            // one state, said once (user, 22/11: "all looked up" above "59 looked up" below was confusing)
            val missing = uiState.missingData
            val tried = uiState.triedData
            // one sentence and one button (user, 22/11: two counts with two look-alike buttons were confusing). The songs
            // looked up before are counted inside the total; the button looks up the ones not looked up yet, and once
            // every one was, it looks them all up again
            val all = missing + tried
            val status = when {
                e.offline -> stringResource(R.string.enrich_offline)
                missing > 0 && tried > 0 -> pluralStringResource(R.plurals.enrich_missing, all, all) + " " + pluralStringResource(R.plurals.enrich_tried_inside, tried, tried)
                missing > 0 -> pluralStringResource(R.plurals.enrich_missing, missing, missing)
                tried > 0 -> pluralStringResource(R.plurals.enrich_tried, tried, tried)
                else -> stringResource(R.string.enrich_nothing)
            }
            // just after a run, what it found comes first
            val done = if (e.total > 0) pluralStringResource(R.plurals.enrich_done, e.filled, e.filled) + " " else ""
            InfoText(done + status, Modifier.testTag(ENRICH_STATUS_TAG))
            if (missing > 0) ActionButton(stringResource(R.string.enrich_start), actions.onEnrich, Modifier.fillMaxWidth().settingsItem("enrich"), icon = AppIcons.Sync, tone = ButtonTone.Tonal)
            else if (tried > 0) ActionButton(stringResource(R.string.enrich_again), actions.onEnrichAgain, Modifier.fillMaxWidth().settingsItem("enrich"), icon = AppIcons.Sync, tone = ButtonTone.Tonal)
        }
        if (e.running) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { if (e.total == 0) 0f else e.done.toFloat() / e.total },
                modifier = Modifier.fillMaxWidth(),
            )
            ActionButton(stringResource(R.string.enrich_stop), actions.onStopEnrich, Modifier.fillMaxWidth(), icon = AppIcons.Stop, tone = ButtonTone.Tonal)
        }
    }
}

const val ENRICH_STATUS_TAG = "enrich_status"

@Composable
private fun LibraryDetail(uiState: SettingsUiState, actions: SettingsActions) {
    // subtitles group the cards (user, 22/11): the songs, importing from sites, copies; erasing everything last, in red
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_songs))
    SettingsCard(stringResource(R.string.library_card)) {
        Text(
            br.app.stagebook.ui.components.songCountText(uiState.songCount) + " · " +
                br.app.stagebook.ui.components.setCountText(uiState.setCount),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.settingsItem("library"),
        )
    }
    EnrichCard(uiState, actions)
    // song tags: splitting national and international songs, once (moved here from the song list's ⋮, user 01/11);
    // Portuguese only
    if (br.app.stagebook.ui.components.nationalTagsShown()) SettingsCard(stringResource(R.string.tags_title)) {
        var ask by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val national = stringResource(R.string.tags_national)
        val international = stringResource(R.string.tags_international)
        // national = the language the app is showing (the tag names come in it too)
        val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
        InfoText(stringResource(R.string.tags_auto_info))
        ActionButton(stringResource(R.string.tags_auto), { ask = actions.onAutoTags(national, international, language, true) }, Modifier.fillMaxWidth().settingsItem("tags"), icon = AppIcons.Label, tone = ButtonTone.Tonal)
        ask?.let { (br, other) ->
            if (br + other == 0) InfoDialog(stringResource(R.string.tags_auto), stringResource(R.string.tags_auto_none), { ask = null })
            else ConfirmDialog(
                stringResource(R.string.tags_auto_confirm, br, other),
                stringResource(R.string.tags_auto_ok),
                { actions.onAutoTags(national, international, language, false) },
                { ask = null },
                destructive = false,
            )
        }
    }
    // finding chorus and verses in songs without part titles: tidying the library, so it lives here, not in the stage
    // look, where it puzzled (user, 02/11)
    SettingsCard(stringResource(R.string.settings_normalize_card)) {
        var confirming by rememberSaveable { mutableStateOf(false) }
        InfoText(stringResource(R.string.settings_normalize_help))
        ActionButton(stringResource(R.string.settings_normalize), { confirming = true }, Modifier.fillMaxWidth().settingsItem("normalize"), tone = ButtonTone.Tonal)
        if (confirming) {
            ConfirmDialog(
                message = stringResource(R.string.settings_normalize_confirm),
                confirmLabel = stringResource(R.string.settings_normalize_ok),
                onConfirm = actions.onNormalize,
                onDismiss = { confirming = false },
                destructive = false,
            )
        }
    }
    HistoryCard(uiState, actions)
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_import))
    ImportSitesDetail(uiState.look, actions)
    br.app.stagebook.ui.components.SettingsSubheader(stringResource(R.string.sub_copies))
    // one format only, .stagebook (user's request, 29/10), with the explanation visible (not hidden in "How it works")
    SettingsCard(stringResource(R.string.backup_save_card)) {
        var chosen by rememberSaveable { mutableStateOf(br.app.stagebook.data.Backup.Part.entries.map { it.name }.toSet()) }
        val parts = br.app.stagebook.data.Backup.Part.entries.filter { it.name in chosen }.toSet()
        InfoText(stringResource(R.string.backup_save_info))
        BackupPartsChecks(br.app.stagebook.data.Backup.Part.entries.toSet(), parts, idPrefix = "backup_") { part, on ->
            chosen = if (on) chosen + part.name else chosen - part.name
        }
        ActionButton(stringResource(R.string.backup_make), { actions.onBackup(parts) }, Modifier.fillMaxWidth().settingsItem("backup_make"), icon = AppIcons.Download, enabled = parts.isNotEmpty())
        InfoText(stringResource(R.string.backup_save_where))
    }
    SettingsCard(stringResource(R.string.backup_open_card)) {
        InfoText(stringResource(R.string.backup_open_info))
        InfoText(stringResource(R.string.backup_open_merge))
        InfoText(stringResource(R.string.backup_open_replace))
        ActionButton(stringResource(R.string.backup_open), actions.onRestore, Modifier.fillMaxWidth().settingsItem("backup_open"), icon = AppIcons.Folder, tone = ButtonTone.Tonal)
        // the Band section only has band content with the band or the internet on (the extras alone leave Now Playing there)
        if (uiState.look.bandOn || uiState.look.internetOn) br.app.stagebook.ui.components.SettingsLinkText(stringResource(R.string.backup_open_other_device), stringResource(R.string.settings_band), SettingsSection.BAND, Modifier.settingsItem("backup_open"), style = MaterialTheme.typography.bodyMedium)
    }
    // the other ways to send songs and setlists live on other screens: here only the map
    SettingsCard(stringResource(R.string.backup_share_card)) {
        InfoText(stringResource(R.string.backup_share_info), Modifier.settingsItem("share"))
    }
    // erase everything, last and in red; the window offers to save the file first and asks for the code
    var resetting by rememberSaveable { mutableStateOf(false) }
    SettingsCard(stringResource(R.string.reset_zone), danger = true) {
        InfoText(stringResource(R.string.reset_info))
        ActionButton(stringResource(R.string.reset_title), { resetting = true }, Modifier.fillMaxWidth().settingsItem("reset"), icon = AppIcons.Delete, tone = ButtonTone.Danger)
    }
    if (resetting) {
        FactoryResetDialog(
            onBackupFirst = { actions.onBackup(br.app.stagebook.data.Backup.Part.entries.toSet()) },
            onReset = { resetting = false; actions.onFactoryReset() },
            onDismiss = { resetting = false },
        )
    }
}

/** Explanation paragraph for the cards (visible, in a softer tone than the main text). */
@Composable
private fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun UpdateDetail(uiState: SettingsUiState, actions: SettingsActions) {
    val up = uiState.update
    SettingsCard(stringResource(R.string.settings_update), help = stringResource(R.string.settings_update_help)) {
        Column(Modifier.settingsItem("about_update"), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(R.string.settings_update_installed, uiState.version), style = MaterialTheme.typography.bodyLarge)
        val status = when (up) {
            UpdateState.UpToDate -> stringResource(R.string.settings_update_latest)
            is UpdateState.Available -> stringResource(R.string.settings_update_available, up.versionName)
            is UpdateState.Downloading -> stringResource(R.string.settings_update_downloading, up.percent)
            UpdateState.Ready -> stringResource(R.string.settings_update_ready)
            UpdateState.Offline -> stringResource(R.string.settings_update_offline)
            UpdateState.DownloadFailed -> stringResource(R.string.settings_update_failed)
            UpdateState.Idle, UpdateState.Checking -> null
        }
        status?.let {
            val error = up == UpdateState.Offline || up == UpdateState.DownloadFailed
            Text(it, style = MaterialTheme.typography.bodyLarge, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
        if (up is UpdateState.Available) br.app.stagebook.ui.components.ReleaseNotes(up.notes)
        if (up is UpdateState.Downloading) {
            LinearProgressIndicator(progress = { up.percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
        when (up) {
            is UpdateState.Available, UpdateState.DownloadFailed ->
                ActionButton(stringResource(R.string.settings_update_download), actions.onDownloadUpdate, Modifier.fillMaxWidth(), icon = AppIcons.Download)
            UpdateState.Ready -> {
                ActionButton(stringResource(R.string.settings_update_install), actions.onInstallUpdate, Modifier.fillMaxWidth(), icon = AppIcons.Download, enabled = !actions.installWaiting)
                if (actions.advanced.autoBlocker) {
                    InfoText(stringResource(R.string.auto_blocker_hint))
                    ActionButton(stringResource(R.string.auto_blocker_open), actions.onAutoBlocker, Modifier.fillMaxWidth(), icon = AppIcons.Public, tone = ButtonTone.Tonal)
                }
            }
            is UpdateState.Downloading -> Unit
            else -> ActionButton(
                stringResource(if (up == UpdateState.Checking) R.string.settings_update_checking else R.string.settings_update_check),
                actions.onCheckUpdate,
                Modifier.fillMaxWidth(),
                enabled = up != UpdateState.Checking,
                tone = ButtonTone.Tonal,
            )
        }
        }
    }
}

// About: the app, updating (check now), privacy in a few lines, the available code and support (donation)
@Composable
private fun AboutDetail(uiState: SettingsUiState, actions: SettingsActions) {
    // the logo, the name and what the app is, on top: the menu has no logo of its own any more (user, 19/11)
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        br.app.stagebook.ui.components.AppLogo()
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    // the help is on the web (GitHub Pages), not inside the app
    SettingsCard(stringResource(R.string.about_help)) {
        Text(stringResource(R.string.about_help_text), style = MaterialTheme.typography.bodyMedium)
        ActionButton(stringResource(R.string.about_help_open), actions.onOpenHelp, Modifier.settingsItem("about_help"), icon = AppIcons.Public, tone = ButtonTone.Tonal)
    }
    if (uiState.look.internetOn) UpdateDetail(uiState, actions)   // checking for a new version uses the internet (T19)
    SettingsCard(stringResource(R.string.about_privacy)) {
        Text(stringResource(R.string.about_privacy_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.settingsItem("about_privacy"))
        SwitchRow(stringResource(R.string.reports_on), uiState.reportsOn, actions.onReportsOn, Modifier.settingsItem("error_reports"), detail = stringResource(R.string.reports_what))
    }
    SettingsCard(stringResource(R.string.about_open_source)) {
        Text(stringResource(R.string.about_open_source_text), style = MaterialTheme.typography.bodyMedium)
        ActionButton(stringResource(R.string.about_see_code), { actions.onOpenLink(AppLinks.REPOSITORY) }, Modifier.settingsItem("about_code"), icon = AppIcons.Public, tone = ButtonTone.Tonal)
    }
    // what the app talks to and what it is made of (user, 22/11); the open source licenses ask for the credit
    SettingsCard(stringResource(R.string.about_credits)) {
        Text(stringResource(R.string.about_services_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.settingsItem("about_credits"))
        Text(stringResource(R.string.about_libraries_text), style = MaterialTheme.typography.bodyMedium)
    }
    SettingsCard(stringResource(R.string.about_support)) {
        Text(stringResource(R.string.about_support_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.settingsItem("about_support"))
        // the button only shows when the donation link is filled in (AppLinks.DONATE)
        if (AppLinks.DONATE.startsWith("https://")) {
            ActionButton(stringResource(R.string.about_donate), { actions.onOpenLink(AppLinks.DONATE) }, Modifier.settingsItem("about_support"), icon = AppIcons.Coffee, tone = ButtonTone.Tonal)
        }
    }
    // the maker's other app, one quiet row after everything about this one
    ActionButton(stringResource(R.string.about_hxpad), { actions.onOpenLink(AppLinks.HXPAD) }, Modifier.settingsItem("about_hxpad"), icon = AppIcons.Public, tone = ButtonTone.Quiet)
}

private val previewState = SettingsUiState(
    loading = false,
    look = Look(pedalName = "PageFlip Firefly"),
    songCount = 42,
    setCount = 3,
    lastKey = PedalKeyUi("PAGE_DOWN", PedalAction.NEXT, "PageFlip Firefly"),
    version = "0.2",
    pedalConnected = true,
)

@LightPreview
@Composable
private fun SettingsLightPreview() = StagebookTheme(darkTheme = false) { SettingsScreen(previewState, SettingsActions()) }

@DarkPreview
@Composable
private fun SettingsDarkPreview() = StagebookTheme(darkTheme = true) { SettingsScreen(previewState, SettingsActions(), section = SettingsSection.PAGE) }
