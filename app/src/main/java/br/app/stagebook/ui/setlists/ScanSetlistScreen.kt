package br.app.stagebook.ui.setlists

import br.app.stagebook.ui.components.QuestionDialog
import br.app.stagebook.ui.components.LocalAppMessage
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import br.app.stagebook.domain.SongMerge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.CircularProgressIndicator
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.stagebook.R
import br.app.stagebook.ui.components.ActionButton
import br.app.stagebook.ui.components.AppIcons
import br.app.stagebook.ui.components.ButtonTone
import br.app.stagebook.ui.components.CenteredContent
import br.app.stagebook.ui.components.NumberBadge
import br.app.stagebook.ui.components.SongFacts
import br.app.stagebook.ui.components.SongListItem
import br.app.stagebook.ui.components.wideLists
import br.app.stagebook.ui.components.NUMBER_COMPACT
import br.app.stagebook.ui.theme.Sizes
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import br.app.stagebook.ui.components.ScreenHeader
import br.app.stagebook.ui.theme.Spacing
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import br.app.stagebook.ui.components.TipIcon

@Composable
fun ScanSetlistRoute(
    onDone: (setId: String) -> Unit,
    onBack: () -> Unit,
    onImport: () -> Unit = {},
    viewModel: ScanSetlistViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val message = LocalAppMessage.current
    var camera by rememberSaveable {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camera = it }
    // asked once and refused: Android no longer shows its question, so the button opens the app's settings; back from
    // there, the permission is read again (device test B-21)
    var asked by rememberSaveable { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        camera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }
    val askCamera = {
        val activity = context as? android.app.Activity
        val androidAsks = activity == null || androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        if (asked && !androidAsks) {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)))
        } else {
            asked = true
            ask.launch(Manifest.permission.CAMERA)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.bandResult.collect { (got, asked) ->
            val msg = if (got > 0) resources.getQuantityString(R.plurals.scan_band_got, asked, got, asked) else resources.getString(R.string.scan_band_none)
            message.show(msg, long = true)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.internetResult.collect { ok ->
            val name = viewModel.internetFrom.value.orEmpty()
            message.show(if (ok) resources.getString(R.string.scan_internet_sent, name) else resources.getString(R.string.scan_internet_failed), long = true)
        }
    }
    LaunchedEffect(Unit) { if (!camera && viewModel.readsQr) ask.launch(Manifest.permission.CAMERA) }
    // the other setlists of the same send went to Received
    val parked by viewModel.parked.collectAsStateWithLifecycle()
    LaunchedEffect(parked) {
        if (parked > 0) { message.show(resources.getQuantityString(R.plurals.scan_parked, parked, parked), long = true); viewModel.parkedShown() }
    }
    ScanSetlistScreen(
        ui = ui,
        cameraAllowed = camera,
        onAskCamera = askCamera,
        onText = viewModel::onText,
        onName = viewModel::setName,
        onChoose = viewModel::choose,
        onScanAgain = viewModel::scanAgain,
        existing = viewModel::existing,
        onCreate = { replace -> viewModel.create(replace)?.let(onDone) },
        onCreateAndImport = { replace -> if (viewModel.createAndImport(replace)) onImport() },
        onAddSongs = {
            val n = viewModel.addSongs()
            message.show(resources.getQuantityString(R.plurals.songs_added, n, n))
            onBack()
        },
        onBack = onBack,
        camera = { onText, modifier -> QrScanner(onText, modifier, onNoCamera = { message.show(resources.getString(R.string.scan_no_camera), long = true) }) },
        byCode = viewModel.code.isNotEmpty(),
        fromLink = viewModel.fromLink,
        canScanAgain = viewModel.code.isNotEmpty() || viewModel.readsQr,
        fromName = viewModel.fromName,
        band = viewModel.bandOnline.collectAsStateWithLifecycle().value,
        asking = viewModel.asking.collectAsStateWithLifecycle().value,
        onAskBand = viewModel::askBand,
        internetFrom = viewModel.internetFrom.collectAsStateWithLifecycle().value,
        onAskInternet = viewModel::askInternet,
        onBandSearch = viewModel::bandSearch,
        changes = viewModel::changes,
        onUseIncoming = viewModel::useIncoming,
        onWantChords = viewModel::searchWithChords,
        onRetry = viewModel::fetch,
        onAcceptInvite = viewModel::acceptInvite,
    )
}

/**
 * Scan a setlist QR and check it before creating. [camera] is the real camera in the app and an empty frame in tests
 * and screenshots.
 */
@Composable
fun ScanSetlistScreen(
    ui: ScanUi,
    cameraAllowed: Boolean,
    onAskCamera: () -> Unit,
    onText: (String) -> Unit,
    onName: (String) -> Unit,
    onChoose: (Int, String?) -> Unit,
    onScanAgain: () -> Unit,
    existing: (String) -> String?,
    onCreate: (replaceId: String?) -> Unit,
    onBack: () -> Unit,
    onCreateAndImport: (replaceId: String?) -> Unit = {},
    camera: @Composable (onText: (String) -> Unit, modifier: Modifier) -> Unit = { _, m -> Box(m) },
    byCode: Boolean = false,
    canScanAgain: Boolean = true,   // what came from the band has nothing to read or fetch again
    onRetry: () -> Unit = {},
    onAddSongs: () -> Unit = {},
    fromName: String = "",   // came from the band: "Received from Ana"
    band: Int = 0,           // from the band on the network now
    asking: Boolean = false,
    onAskBand: () -> Unit = {},
    internetFrom: String? = null,
    onAskInternet: () -> Unit = {},
    onBandSearch: (Boolean) -> Unit = {},
    changes: (Int) -> List<SongMerge.Change> = { emptyList() },
    onUseIncoming: (Int, Boolean) -> Unit = { _, _ -> },
    onWantChords: (Int, Boolean) -> Unit = { _, _ -> },
    onAcceptInvite: () -> Unit = {},
    fromLink: Boolean = false,   // came from a link: no word about the 3 words (user, 07/11)
) {
    var comparing by rememberSaveable { mutableStateOf<Int?>(null) }   // row with "See what changes" open
    // leaving the review without creating or adding always asks first (user, 30/11): the arrow and the system's back
    // are easy to hit, and the choices made on the rows go with the screen
    var leaving by rememberSaveable { mutableStateOf(false) }
    val reviewing = ui is ScanUi.Review
    val back = { if (reviewing) leaving = true else onBack() }
    androidx.activity.compose.BackHandler(enabled = reviewing) { leaving = true }
    if (leaving && reviewing) br.app.stagebook.ui.components.ConfirmDialog(
        stringResource(if ((ui as? ScanUi.Review)?.songsOnly == true) R.string.scan_leave_songs_confirm else R.string.scan_leave_confirm),
        stringResource(R.string.scan_leave), onConfirm = onBack, onDismiss = { leaving = false },
    )
    CenteredContent(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Spacing.m)) {
            ScreenHeader(
                if (fromName.isNotEmpty()) stringResource(R.string.scan_from, fromName) else stringResource(
                    when {
                        (ui as? ScanUi.Review)?.songsOnly == true -> R.string.scan_songs_title
                        // reviewing: "Review setlist", however it arrived (the camera and the code are done by now)
                        ui is ScanUi.Review -> R.string.scan_review_title
                        ui is ScanUi.Invite -> R.string.invite_title
                        byCode && fromLink -> R.string.scan_link_title
                        byCode -> R.string.scan_code_title
                        else -> R.string.scan_title
                    },
                ),
                Modifier.padding(top = Spacing.s, bottom = Spacing.m), onBack = back,
            ) {
                // reading or fetching again is an icon by the title: the bottom is for what the review decides (user, 30/11)
                if (ui is ScanUi.Review && !ui.songsOnly && canScanAgain) TipIcon(
                    stringResource(if (byCode) R.string.scan_fetch_again else R.string.scan_again),
                    if (byCode) AppIcons.Public else AppIcons.QrCode, onScanAgain,
                )
            }
            when (ui) {
                is ScanUi.Scanning -> Scanning(ui, cameraAllowed, onAskCamera, onText, camera)
                is ScanUi.Fetching -> Fetching(ui, onRetry, fromLink)
                is ScanUi.Invite -> InvitePanel(ui, onAcceptInvite, onBack)
                is ScanUi.Review -> {
                    // missing songs: searches for the band while the review is open (to ask them before the sites)
                    val missing = !ui.songsOnly && ui.rows.any { it.chosen == null && !it.carried && it.candidates.isEmpty() }
                    DisposableEffect(missing) {
                        if (missing) onBandSearch(true)
                        onDispose { if (missing) onBandSearch(false) }
                    }
                    if (ui.songsOnly) SongsReview(ui, onAddSongs, { comparing = it }, onWantChords, onUseIncoming)
                    else Review(ui, onName, onChoose, existing, onCreate, onCreateAndImport, band, asking, onAskBand, { comparing = it }, onWantChords, onUseIncoming, internetFrom, onAskInternet)
                    comparing?.let { i ->
                        // the diff of two lyrics, once per song compared (not on every recomposition)
                        val diff = androidx.compose.runtime.remember(i, ui.rows.getOrNull(i)) { changes(i) }
                        ChangesDialog(
                            diff, useIncoming = ui.rows.getOrNull(i)?.useIncoming == true,
                            onChoose = { use -> onUseIncoming(i, use); comparing = null },
                            onDismiss = { comparing = null },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Scanning(
    ui: ScanUi.Scanning,
    cameraAllowed: Boolean,
    onAskCamera: () -> Unit,
    onText: (String) -> Unit,
    camera: @Composable (onText: (String) -> Unit, modifier: Modifier) -> Unit,
) {
    // without the camera: an empty state in the middle (camera icon, why, the button), not the "point the camera" hint;
    // the hint had no color of its own and came out black on the dark background (device test B-21)
    if (!cameraAllowed) {
        br.app.stagebook.ui.components.EmptyState(
            AppIcons.PhotoCamera,
            stringResource(R.string.scan_no_camera),
            stringResource(R.string.scan_no_camera_why),
            action = { ActionButton(stringResource(R.string.scan_allow_camera), onAskCamera, icon = AppIcons.PhotoCamera) },
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(stringResource(R.string.scan_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Box(
            Modifier.fillMaxWidth().weight(1f, fill = false).clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            camera(onText, Modifier.fillMaxSize())
        }
        ui.problem?.let { p ->
            // newer app: "Update the app" is a link to About, where the update is (user, 01/11)
            if (p == ScanProblem.NEWER) br.app.stagebook.ui.components.StatusBox(br.app.stagebook.ui.components.StatusTone.PROBLEM) {
                br.app.stagebook.ui.components.SettingsLinkText(
                    stringResource(R.string.scan_newer_link), stringResource(R.string.scan_update_link),
                    br.app.stagebook.ui.settings.SettingsSection.ABOUT, style = MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.LocalContentColor.current,
                )
            } else br.app.stagebook.ui.components.StatusNote(
                stringResource(
                    when (p) {
                        ScanProblem.INCOMPLETE -> R.string.scan_incomplete
                        ScanProblem.NEWER -> R.string.scan_newer
                        ScanProblem.NOT_SETLIST -> R.string.scan_not_setlist
                    },
                ),
                br.app.stagebook.ui.components.StatusTone.PROBLEM,
            )
        }
    }
}

@Composable
private fun Review(
    ui: ScanUi.Review,
    onName: (String) -> Unit,
    onChoose: (Int, String?) -> Unit,
    existing: (String) -> String?,
    onCreate: (replaceId: String?) -> Unit,
    onCreateAndImport: (replaceId: String?) -> Unit,
    band: Int = 0,
    asking: Boolean = false,
    onAskBand: () -> Unit = {},
    onCompare: (Int) -> Unit = {},
    onWantChords: (Int, Boolean) -> Unit = { _, _ -> },
    onUseIncoming: (Int, Boolean) -> Unit = { _, _ -> },
    internetFrom: String? = null,
    onAskInternet: () -> Unit = {},
) {
    var confirmMissing by rememberSaveable { mutableStateOf(false) }
    var nameTaken by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by rememberSaveable { mutableStateOf(false) }   // the repeated name came from "Import the missing ones"
    fun finish(replace: String?) = if (importing) onCreateAndImport(replace) else onCreate(replace)
    // first say what's left out; then, if the name exists, ask whether to replace or create another
    fun goName() { existing(ui.name.trim())?.let { nameTaken = it } ?: finish(null) }
    fun go() { importing = false; if (ui.missing.isNotEmpty()) confirmMissing = true else goName() }
    // import the missing ones: the setlist is created with the found ones and the importer opens searching for the
    // first missing one
    fun goImport() { importing = true; goName() }
    val toImport = ui.rows.count { it.chosen == null && !it.carried && it.candidates.isEmpty() }

    val ready = ui.rows.count { it.group() == ReviewGroup.READY }
    val toDecide = ui.rows.count { it.group() == ReviewGroup.DECIDE }
    // the sender's breaks that stay with the songs going in now; nothing about breaks when none came or none stays
    val breaks = ui.breakCount
    // a count of the summary tapped: only those songs show, each with the number it has in the setlist
    var filter by rememberSaveable { mutableStateOf<ReviewGroup?>(null) }
    // a group that emptied (the last choice made, the band brought the missing ones) stops filtering
    if (filter != null && ui.rows.none { it.group() == filter }) filter = null
    var getting by rememberSaveable { mutableStateOf(false) }   // the sheet with the ways to get the missing songs
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(ui.name, onName, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.scan_name)) }, singleLine = true)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically,
        ) {
            GroupChip(ReviewGroup.READY, ready, filter) { filter = it }
            if (toDecide > 0) GroupChip(ReviewGroup.DECIDE, toDecide, filter) { filter = it }
            if (toImport > 0) GroupChip(ReviewGroup.MISSING, toImport, filter) { filter = it }
            if (breaks > 0) Text(pluralStringResource(R.plurals.break_count, breaks, breaks), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val shown = remember(ui.rows, filter) { ui.rows.withIndex().filter { filter == null || it.value.group() == filter } }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.index }) { (i, row) -> RowItem(i + 1, row, { onChoose(i, it) }, { onCompare(i) }, { onWantChords(i, it) }, { onUseIncoming(i, it) }) }
        }
        // always in sight, whatever the list's length: how to get the missing ones, and the one thing the review is for
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // the sheet closes when the band is asked: the wait is said here, where the answer will show
            if (toImport > 0 && asking) ActionButton(stringResource(R.string.scan_asking_band), {}, icon = AppIcons.Group, tone = ButtonTone.Tonal, enabled = false)
            else if (toImport > 0) ActionButton(pluralStringResource(R.plurals.scan_get_missing, toImport, toImport), { getting = true }, icon = AppIcons.Download, tone = ButtonTone.Tonal)
            else Spacer(Modifier)
            ActionButton(stringResource(R.string.scan_create), { go() }, icon = AppIcons.Check, enabled = ui.name.isNotBlank() && ready > 0)
        }
    }
    if (getting) MissingSheet(
        titles = ui.rows.filter { it.group() == ReviewGroup.MISSING }.map { it.title },
        band = band, asking = asking, internetFrom = internetFrom, canImport = ui.name.isNotBlank(),
        onAskBand = { getting = false; onAskBand() },
        onAskInternet = { getting = false; onAskInternet() },
        onImport = { getting = false; goImport() },
        onDismiss = { getting = false },
    )
    // "Create setlist" with missing songs: says what's left out and offers the right path (import), against a wrong tap
    if (confirmMissing) {
        br.app.stagebook.ui.components.FollowBusyWhile()
        AlertDialog(
            onDismissRequest = { confirmMissing = false },
            title = { Text(pluralStringResource(R.plurals.scan_missing_title, ui.missing.size, ui.missing.size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(ui.missing.joinToString("\n") { "• " + it.title }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (toImport > 0) {
                        ActionButton(
                            pluralStringResource(R.plurals.scan_get_missing, toImport, toImport),
                            { confirmMissing = false; getting = true }, Modifier.fillMaxWidth(), icon = AppIcons.Download,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { confirmMissing = false; goName() }) { Text(stringResource(R.string.scan_create_without)) } },
            dismissButton = { TextButton(onClick = { confirmMissing = false }) { Text(stringResource(R.string.action_back)) } },
        )
    }
    nameTaken?.let { id ->
        QuestionDialog(
            stringResource(R.string.scan_name_taken), stringResource(R.string.scan_name_taken_text, ui.name.trim()),
            stringResource(R.string.scan_replace), { nameTaken = null; finish(id) },
            stringResource(R.string.scan_create_other), { nameTaken = null; finish(null) },
            onOutside = { nameTaken = null },
        )
    }
}

// loose songs received: the new ones go into the library; the ones already here stay as they are
@Composable
private fun SongsReview(
    ui: ScanUi.Review,
    onAdd: () -> Unit,
    onCompare: (Int) -> Unit,
    onWantChords: (Int, Boolean) -> Unit = { _, _ -> },
    onUseIncoming: (Int, Boolean) -> Unit = { _, _ -> },
) {
    val new = ui.rows.count { it.carried }
    val updates = ui.rows.count { it.useIncoming }
    // the same screen as a setlist's review: the counts on top (a tap filters), the rows, the action always in sight
    var filter by rememberSaveable { mutableStateOf<SongGroup?>(null) }
    if (filter != null && ui.rows.none { it.songGroup() == filter }) filter = null
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Triple(SongGroup.NEW, AppIcons.Download to scheme.primary, R.plurals.scan_songs_new),
                Triple(SongGroup.OTHER, AppIcons.Warning to scheme.tertiary, R.plurals.scan_songs_other),
                Triple(SongGroup.HAVE, AppIcons.Check to scheme.onSurfaceVariant, R.plurals.scan_songs_have),
                Triple(SongGroup.MISSING, AppIcons.Close to scheme.error, R.plurals.scan_missing_count),
            ).forEach { (group, look, text) ->
                val count = ui.rows.count { it.songGroup() == group }
                if (count > 0) CountChip(look.first, look.second, pluralStringResource(text, count, count), filter == group) { filter = if (filter == group) null else group }
            }
        }
        HorizontalDivider(color = scheme.outlineVariant)
        val shown = remember(ui.rows, filter) { ui.rows.withIndex().filter { filter == null || it.value.songGroup() == filter } }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.index }) { (i, row) ->
                val (icon, tint, note) = when {
                    row.wantChords || (row.carried && row.lyricsOnly) -> Triple(AppIcons.Warning, MaterialTheme.colorScheme.tertiary, R.string.scan_song_new_lyrics_only)
                    row.carried -> Triple(AppIcons.Download, MaterialTheme.colorScheme.primary, R.string.scan_song_new)
                    row.differs -> Triple(AppIcons.Warning, MaterialTheme.colorScheme.tertiary, R.string.scan_version_other)
                    row.found -> Triple(AppIcons.Check, MaterialTheme.colorScheme.onSurfaceVariant, R.string.scan_song_have)
                    else -> Triple(AppIcons.Close, MaterialTheme.colorScheme.error, R.string.scan_song_missing)
                }
                val lyricsChoice = (row.carried && row.lyricsOnly) || row.wantChords
                ReviewRow(
                    i + 1, row, icon, tint, stringResource(note),
                    controls = if (!row.differs && !lyricsChoice) null else {
                        {
                            if (row.differs) {
                                VersionChoice(row.useIncoming, { onUseIncoming(i, it) }, { onCompare(i) })
                            }
                            if (lyricsChoice) {
                                TwoChoices(stringResource(R.string.scan_add_lyrics), stringResource(R.string.scan_dont_add), second = row.wantChords) { onWantChords(i, it) }
                            }
                        }
                    },
                )
            }
        }
        // the label says everything the button does: new songs in, chosen versions updated
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s), horizontalArrangement = Arrangement.End) {
            ActionButton(
                when {
                    new > 0 && updates > 0 -> stringResource(R.string.scan_songs_add_update, new, updates)
                    new > 0 -> pluralStringResource(R.plurals.scan_songs_add, new, new)
                    else -> pluralStringResource(R.plurals.scan_songs_update, updates, updates)
                },
                onAdd, icon = AppIcons.Check, enabled = new > 0 || updates > 0,
            )
        }
    }
}

/**
 * An invite to the band (user, 07/11): who invites, accept or not; then that it's done. Someone else already took it
 * (single use): only that, and a new one has to be asked for.
 */
@Composable
private fun InvitePanel(ui: ScanUi.Invite, onAccept: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (ui.joined || ui.used) {
            if (ui.joined) br.app.stagebook.ui.components.StatusNote(stringResource(R.string.invite_joined, ui.name), br.app.stagebook.ui.components.StatusTone.OK)
            else br.app.stagebook.ui.components.StatusNote(stringResource(R.string.invite_used, ui.name), br.app.stagebook.ui.components.StatusTone.PROBLEM)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { ActionButton(stringResource(R.string.action_ok), onBack) }
        } else {
            // the color said outright: this screen has no Surface under it, and the default came out dark on dark (S26, 07/11)
            Text(stringResource(R.string.invite_text, ui.name), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ActionButton(stringResource(R.string.invite_decline), onBack, icon = AppIcons.Close, tone = ButtonTone.Quiet)
                ActionButton(stringResource(R.string.invite_accept), onAccept, icon = AppIcons.Group)
            }
        }
    }
}

@Composable
private fun Fetching(ui: ScanUi.Fetching, onRetry: () -> Unit, fromLink: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m), horizontalAlignment = Alignment.CenterHorizontally) {
        when (ui.problem) {
            null -> {
                CircularProgressIndicator()
                // no Surface under this screen: without its own color the text came out dark on dark (S26, 07/11)
                Text(
                    stringResource(if (fromLink) R.string.scan_link_loading else R.string.scan_code_loading),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                )
            }
            else -> {
                if (ui.problem == CodeProblem.NEWER) br.app.stagebook.ui.components.StatusBox(br.app.stagebook.ui.components.StatusTone.PROBLEM) {
                    br.app.stagebook.ui.components.SettingsLinkText(
                        stringResource(R.string.scan_newer_link), stringResource(R.string.scan_update_link),
                        br.app.stagebook.ui.settings.SettingsSection.ABOUT, style = MaterialTheme.typography.bodyMedium, color = androidx.compose.material3.LocalContentColor.current,
                    )
                } else br.app.stagebook.ui.components.StatusNote(
                    stringResource(
                        when (ui.problem) {
                            CodeProblem.NOT_FOUND -> if (fromLink) R.string.scan_link_not_found else R.string.scan_code_not_found
                            CodeProblem.NEWER -> R.string.scan_newer
                            CodeProblem.OFFLINE -> R.string.scan_code_offline
                        },
                    ) + if (ui.problem == CodeProblem.NOT_FOUND && !fromLink) " " + stringResource(R.string.invite_needs_link) else "",   // typed words can't tell an invite from a wrong code
                    br.app.stagebook.ui.components.StatusTone.PROBLEM,
                )
                ActionButton(stringResource(R.string.scan_code_retry), onRetry, icon = AppIcons.Undo, tone = ButtonTone.Tonal)
            }
        }
    }
}

/** Where a song of the review stands: going in, waiting for a choice between similar ones, or not in the library. */
private enum class ReviewGroup { READY, DECIDE, MISSING }

private fun ScanRow.group() = when {
    chosen != null || carried -> ReviewGroup.READY
    candidates.isEmpty() -> ReviewGroup.MISSING
    else -> ReviewGroup.DECIDE
}

/** A count of the summary; tapped, the list shows only that group, and tapped again, all of it. */
@Composable
private fun GroupChip(group: ReviewGroup, count: Int, chosen: ReviewGroup?, onFilter: (ReviewGroup?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (icon, tint, text) = when (group) {
        ReviewGroup.READY -> Triple(AppIcons.Check, scheme.primary, R.plurals.scan_ready)
        ReviewGroup.DECIDE -> Triple(AppIcons.Warning, scheme.tertiary, R.plurals.scan_to_decide)
        ReviewGroup.MISSING -> Triple(AppIcons.Close, scheme.error, R.plurals.scan_missing_count)
    }
    CountChip(icon, tint, pluralStringResource(text, count, count), chosen == group) { onFilter(if (chosen == group) null else group) }
}

@Composable
private fun CountChip(icon: ImageVector, tint: Color, text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(text) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = tint) })
}

/** Where a loose song received stands: new here, another version of one I have, one I have as it is, or one that didn't come. */
private enum class SongGroup { NEW, OTHER, HAVE, MISSING }

private fun ScanRow.songGroup() = when {
    carried || wantChords -> SongGroup.NEW
    differs -> SongGroup.OTHER
    found -> SongGroup.HAVE
    else -> SongGroup.MISSING
}

/**
 * A song of the review: the setlist's row (small number, title, artist, what the song has) with how it stands as an
 * icon at the end, in the colour of how sure it is. Only a song that asks for something gets more under it: [state] in
 * words, with [stateEnd] beside it, and the [controls] (user, 30/11: a card with a sentence for every song made a
 * 16-song setlist four screens long). The facts are the library song's, when there is one.
 */
@Composable
private fun ReviewRow(
    number: Int,
    row: ScanRow,
    icon: ImageVector,
    tint: Color,
    state: String,
    stateEnd: (@Composable () -> Unit)? = null,
    controls: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val mine = row.candidates.firstOrNull { it.id == row.chosen }
    val more = stateEnd != null || controls != null
    Column {
        SongListItem(
            title = row.title,
            subtitle = row.artist,
            onClick = null,
            containerColor = Color.Transparent,
            inline = wideLists(),
            startPadding = 0.dp,
            gap = Spacing.s,
            titleLines = 1,
            dense = true,
            leading = { NumberBadge(number, compact = true) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    mine?.let { SongFacts(it.songKey, it.bpm, it.capo, it.hasTrack) }
                    // with nothing under the row the icon is all that says the state: it carries the words for who can't
                    // see it. A row that says its state in words has the icon beside those words (user, 30/11)
                    if (!more) Icon(icon, state, Modifier.size(20.dp), tint = tint)
                }
            },
        )
        // under the title, not under the number
        if (more) Column(Modifier.padding(start = NUMBER_COMPACT + Spacing.s, bottom = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(icon, null, Modifier.size(20.dp), tint = tint)
                Text(state, style = MaterialTheme.typography.bodyMedium, color = tint)
                stateEnd?.invoke()
            }
            controls?.invoke(this)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

// a song from the QR: found (✓), uncertain (pick or leave out) or not in the library (✕)
@Composable
private fun RowItem(
    number: Int,
    row: ScanRow,
    onChoose: (String?) -> Unit,
    onCompare: () -> Unit = {},
    onWantChords: (Boolean) -> Unit = {},
    onUseIncoming: (Boolean) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    // one mark for each way a song stands: ✓ here, ⤓ comes in, ✕ missing, at the row's end; a row with a choice to make
    // has the orange triangle before its sentence (user, 30/11: the "i" is what opens an explanation on other screens)
    when {
        // I already have another version: Keep mine | Use theirs, and what changes
        row.found && row.differs -> ReviewRow(number, row, AppIcons.Warning, scheme.tertiary, stringResource(R.string.scan_version_other)) {
            VersionChoice(row.useIncoming, onUseIncoming, onCompare)
        }
        row.found -> ReviewRow(number, row, AppIcons.Check, scheme.primary, stringResource(R.string.scan_found_row))
        // lyrics and chords profile: one that came with lyrics only can be refused and searched with chords on
        // the sites. Came with lyrics only: both options side by side, the chosen one marked
        row.wantChords || (row.carried && row.lyricsOnly) -> ReviewRow(
            number, row, AppIcons.Warning, scheme.tertiary, stringResource(R.string.scan_lyrics_only_row),
        ) {
            TwoChoices(stringResource(R.string.scan_accept_lyrics), stringResource(R.string.scan_search_chords), second = row.wantChords) { onWantChords(it) }
        }
        row.carried -> ReviewRow(
            number, row, AppIcons.Download, scheme.primary,
            stringResource(if (row.fromBand) R.string.scan_band_row else R.string.scan_carried_row),
        )
        row.candidates.isEmpty() -> ReviewRow(number, row, AppIcons.Close, scheme.error, stringResource(R.string.scan_missing_row))
        else -> ReviewRow(
            number, row, AppIcons.Warning, scheme.tertiary, pluralStringResource(R.plurals.scan_candidates, row.candidates.size, row.candidates.size),
            stateEnd = { CandidatesMenu(row, onChoose) },
        )
    }
}

/** "Choose ▾" on the row of a song with similar ones in the library: each candidate is the setlist's row, in a menu. */
@Composable
private fun CandidatesMenu(row: ScanRow, onChoose: (String?) -> Unit) {
    var open by androidx.compose.runtime.remember { mutableStateOf(false) }
    val chosen = row.candidates.firstOrNull { it.id == row.chosen }
    Box {
        androidx.compose.material3.OutlinedButton(
            onClick = { open = true },
            shape = androidx.compose.foundation.shape.CircleShape,
            contentPadding = PaddingValues(start = Spacing.m, end = Spacing.s),
            modifier = Modifier.heightIn(max = Sizes.touch - Spacing.s),
        ) {
            Text(chosen?.title ?: stringResource(R.string.scan_choose), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = CHOSEN_WIDTH))
            Icon(AppIcons.ExpandMore, null, Modifier.size(18.dp))
        }
        br.app.stagebook.ui.components.FollowBusyWhile(open)
        androidx.compose.material3.DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            containerColor = br.app.stagebook.ui.components.AppMenu.color, shadowElevation = br.app.stagebook.ui.components.AppMenu.shadow, border = br.app.stagebook.ui.components.AppMenu.border,
        ) {
            row.candidates.forEach { c ->
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        SongListItem(
                            title = c.title, subtitle = c.author, onClick = null, containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            gap = Spacing.s, titleLines = 1, dense = true,
                            titleStyle = MaterialTheme.typography.titleMedium,
                            trailing = { SongFacts(c.songKey, c.bpm, c.capo, c.hasTrack) },
                            modifier = Modifier.widthIn(max = MENU_WIDTH),
                        )
                    },
                    onClick = { onChoose(c.id); open = false },
                    contentPadding = PaddingValues(0.dp),
                )
            }
            androidx.compose.material3.DropdownMenuItem(text = { Text(stringResource(R.string.scan_leave_out)) }, onClick = { onChoose(null); open = false })
        }
    }
}

private val CHOSEN_WIDTH = 140.dp
private val MENU_WIDTH = 320.dp

// "See what changes": the lyrics lines leaving (mine) and coming in (theirs); my chords stay either way
@Composable
private fun ChangesDialog(changes: List<SongMerge.Change>, useIncoming: Boolean, onChoose: (Boolean) -> Unit, onDismiss: () -> Unit) {
    br.app.stagebook.ui.components.FollowBusyWhile()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scan_changes_title)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (changes.isEmpty()) item { Text(stringResource(R.string.scan_changes_chords_only), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                itemsIndexed(changes) { _, c ->
                    val added = c.kind == SongMerge.Kind.ADDED
                    Text(
                        (if (added) "+ " else "− ") + c.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (added) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
                item {
                    Text(stringResource(R.string.scan_changes_keep_chords), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onChoose(true) }) { Text(stringResource(R.string.scan_use_theirs)) } },
        dismissButton = { TextButton(onClick = { onChoose(false) }) { Text(stringResource(R.string.scan_keep_mine)) } },
    )
}

/**
 * Another version of a song I have: Keep mine | Use theirs, and the eye that shows what changes, on one line (user,
 * 30/11: with "See what changes" on a line of its own the block was too tall).
 */
@Composable
private fun VersionChoice(useIncoming: Boolean, onUseIncoming: (Boolean) -> Unit, onCompare: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TwoChoices(stringResource(R.string.scan_keep_mine), stringResource(R.string.scan_use_theirs), second = useIncoming, modifier = Modifier.weight(1f), onChoose = onUseIncoming)
        TipIcon(stringResource(R.string.scan_see_changes), AppIcons.Difference, onCompare, tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Two options side by side, the chosen one marked ([second] = the right one): shows what will happen, without guessing.
 */
@Composable
private fun TwoChoices(first: String, secondLabel: String, second: Boolean, modifier: Modifier = Modifier, onChoose: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        listOf(first to false, secondLabel to true).forEachIndexed { i, (label, value) ->
            SegmentedButton(
                selected = second == value,
                onClick = { onChoose(value) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
                label = { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            )
        }
    }
}
