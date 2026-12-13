package br.app.stagebook.ui.share

import br.app.stagebook.ui.components.AppMenu
import br.app.stagebook.ui.components.LocalAppMessage
import br.app.stagebook.ui.components.SwitchRow
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.app.stagebook.R
import br.app.stagebook.domain.ShareCode
import br.app.stagebook.ui.components.AppIcons
import br.app.stagebook.ui.components.TextInputDialog
import br.app.stagebook.ui.theme.Spacing

// Share (setlist or loose songs): the sheet with the ways to send and the internet code dialog.

/** The ways to bring songs in, as menu items: sync with the band, what the band sent, the sites, the QR and the 3 words. */
@Composable
internal fun ImportMenuItems(
    online: Boolean, onScan: () -> Unit, onSites: (() -> Unit)?, received: Int, onReceived: () -> Unit, onSync: (() -> Unit)?,
    internetOn: Boolean, localNet: Boolean, close: () -> Unit, onType: () -> Unit,
) {
    onSync?.let { sync ->
        DropdownMenuItem(
            text = { Text(stringResource(if (localNet) R.string.import_sync_band else R.string.import_sync_band_offline)) },
            onClick = { close(); sync() },
            leadingIcon = { Icon(if (localNet) AppIcons.Sync else AppIcons.CloudOff, null) },
            enabled = localNet,
        )
    }
    if (received > 0) {
        DropdownMenuItem(
            text = { Text(pluralStringResource(R.plurals.import_received, received, received)) },
            onClick = { close(); onReceived() },
            leadingIcon = { Icon(AppIcons.Group, null) },
        )
    }
    onSites?.let { sites ->
        DropdownMenuItem(
            text = { Text(stringResource(if (online) R.string.import_from_sites else R.string.import_from_sites_offline)) },
            onClick = { close(); sites() },
            leadingIcon = { Icon(if (online) AppIcons.Public else AppIcons.CloudOff, null) },
            enabled = online,
        )
    }
    DropdownMenuItem(
        text = { Text(stringResource(R.string.sets_scan)) },
        onClick = { close(); onScan() },
        leadingIcon = { Icon(AppIcons.QrCode, null) },
    )
    if (internetOn) DropdownMenuItem(
        text = { Text(stringResource(if (online) R.string.sets_type_code else R.string.sets_type_code_offline)) },
        onClick = { close(); onType() },
        leadingIcon = { Icon(AppIcons.Edit, null) },
        enabled = online,
    )
}

/**
 * The + at the bottom of the library drawer (SongbookPro's): one menu with what brings something new in. [onNew], when
 * given, is the first item (a new song); the rest are the import ways ([ImportMenuItems]). Whatever arrives by QR or
 * code (setlist or loose songs) opens the right review, whatever the tab.
 */
@Composable
fun AddMenuButton(
    online: Boolean,
    onScan: () -> Unit,
    onCode: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNew: (() -> Unit)? = null,
    @androidx.annotation.StringRes newLabel: Int = R.string.songs_new,   // what [onNew] makes: a song, or a setlist
    onPdfs: (() -> Unit)? = null,   // "Import PDFs": songs from PDF files (only in the song list)
    onPdfSites: (() -> Unit)? = null,   // "PDFs from sites": the browser on the score sites
    onSites: (() -> Unit)? = null,
    received: Int = 0,
    onReceived: () -> Unit = {},
    onSync: (() -> Unit)? = null,
    internetOn: Boolean = true,
    localNet: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        androidx.compose.material3.IconButton(onClick = { open = true }) {
            Icon(AppIcons.Add, stringResource(R.string.add_menu))
        }
        br.app.stagebook.ui.components.FollowBusyWhile(open)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = AppMenu.color, shadowElevation = AppMenu.shadow, border = AppMenu.border) {
            onNew?.let { new ->
                DropdownMenuItem(text = { Text(stringResource(newLabel)) }, onClick = { open = false; new() }, leadingIcon = { Icon(AppIcons.Add, null) })
            }
            onPdfs?.let { pdfs ->
                DropdownMenuItem(text = { Text(stringResource(R.string.import_pdfs)) }, onClick = { open = false; pdfs() }, leadingIcon = { Icon(AppIcons.Document, null) })
            }
            onPdfSites?.let { sites ->
                DropdownMenuItem(text = { Text(stringResource(R.string.import_pdf_sites)) }, onClick = { open = false; sites() }, leadingIcon = { Icon(AppIcons.Download, null) })
            }
            ImportMenuItems(online, onScan, onSites, received, onReceived, onSync, internetOn, localNet, close = { open = false }, onType = { typing = true })
        }
    }
    if (typing) {
        TextInputDialog(
            stringResource(R.string.sets_type_code), "", stringResource(R.string.sets_code_hint),
            onConfirm = { typing = false; if (it.isNotBlank()) onCode(it.trim()) },
            onDismiss = { typing = false },
        )
    }
}

/** Shows how many band devices got the send (or that nobody got it); [onShown] runs right after the message is shown. */
@Composable
fun BandResultMessage(results: kotlinx.coroutines.flow.Flow<BandSent>, onShown: () -> Unit = {}) {
    val message = LocalAppMessage.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    androidx.compose.runtime.LaunchedEffect(results) {
        results.collect { sent ->
            message.show(bandSentText(resources, sent), long = true)
            onShown()
        }
    }
}

/** The line after a send to the band: who has it now and who gets it later, never the two as one number. */
internal fun bandSentText(resources: android.content.res.Resources, sent: BandSent): String = when {
    sent.wifi > 0 && sent.queued > 0 -> resources.getQuantityString(R.plurals.share_band_wifi_now, sent.wifi, sent.wifi) + " " + resources.getString(R.string.share_band_rest_queue)
    sent.wifi > 0 -> resources.getQuantityString(R.plurals.share_band_wifi_now, sent.wifi, sent.wifi)
    sent.queued > 0 -> resources.getString(R.string.share_band_all_queue)
    else -> resources.getString(R.string.share_band_failed)
}

/** What to do with the ready code: copy it or send it through a messaging app on the device (WhatsApp, email, SMS…). */
class CodeActions(val copy: (code: String) -> Unit, val share: (sent: CloudUi.Sent) -> Unit)

@Composable
fun rememberCodeActions(): CodeActions {
    val context = LocalContext.current
    val text = stringResource(R.string.share_message)
    val textSongs = stringResource(R.string.share_message_songs)
    val copied = stringResource(R.string.share_copied)
    val message = LocalAppMessage.current
    return remember(context, text, textSongs, copied, message) {
        CodeActions(
            copy = { code ->
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Stagebook", code))
                message.show(copied)
            },
            share = { sent -> shareText(context, codeMessage(text, textSongs, sent, br.app.stagebook.data.Languages.shownTag(context))) },
        )
    }
}

/**
 * The message that goes with a code: the link to tap (user, 07/11) and the 3 words to type. [Sent.name] empty = loose
 * songs ([songs] template), else the setlists' names ([setlist] template). The link also says, in [lang], what was sent
 * and by whom, for the site.
 */
internal fun codeMessage(setlist: String, songs: String, sent: CloudUi.Sent, lang: String): String {
    val kind = if (sent.setlist.isEmpty()) ShareCode.LinkKind.SONGS else ShareCode.LinkKind.SETLIST
    val link = ShareCode.link(sent.code, kind, sent.from, sent.setlist, lang)
    return if (sent.name.isEmpty()) songs.format(link, sent.code) else setlist.format(sent.name, link, sent.code)
}

/** The band invite's message ([template] = band_invite_message): who invites and the link (the invite opens only from it). */
internal fun inviteMessage(template: String, from: String, code: String, lang: String): String =
    template.format(from, ShareCode.link(code, ShareCode.LinkKind.INVITE, from, lang = lang))

/** Opens Android's share sheet with [text] (WhatsApp, email, SMS…). */
fun shareText(context: android.content.Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}

/** Sending over the internet: sending, sent (with the code) or failed. */
@Immutable
sealed interface CloudUi {
    data object Sending : CloudUi
    /**
     * [joined]: who already accepted and joined the band (shows in the dialog while it's open). [from] and [setlist]
     * (the first setlist's name; empty = loose songs) go in the link.
     */
    data class Sent(
        val code: String, val name: String, val songs: Int, val skipped: Int, val qr: ImageBitmap? = null, val joined: List<String> = emptyList(),
        val from: String = "", val setlist: String = name,
    ) : CloudUi
    data object Failed : CloudUi
}

/**
 * The "Share" sheet: each way to send only shows when it can be used (QR always; band only with a band member on the
 * network now; internet only with internet). Open, it turns on the band search ([onSearch]); closed, it turns it off
 * (battery).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    songs: Int,
    online: Boolean,
    onQr: (() -> Unit)?,
    onInternet: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    band: Int = 0,
    onBand: (withSongs: Boolean, wifiOnly: Boolean) -> Unit = { _, _ -> },
    onSearch: (Boolean) -> Unit = {},
    internetOn: Boolean = true,
    limits: ShareLimits? = null,   // null: one list with [songs] songs (a setlist when there's a QR, else loose songs)
) {
    DisposableEffect(Unit) {
        onSearch(true)
        onDispose { onSearch(false) }
    }
    br.app.stagebook.ui.components.FollowBusyWhile()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        ShareOptions(songs, online, onQr, onInternet, Modifier.padding(bottom = Spacing.l), band, onBand, internetOn, limits ?: ShareLimits(lists = 1, songs = songs, setlists = onQr != null))
    }
}

/**
 * What's being shared, for each way's limit ([br.app.stagebook.domain.BandContent]): [lists] setlists (loose songs are
 * one list) and [songs] songs that can go along; [setlists] true offers sending only the titles.
 */
@Immutable
data class ShareLimits(val lists: Int = 1, val songs: Int = 0, val setlists: Boolean = false, val pdfSizes: List<Long> = emptyList())

/**
 * The sheet's content (separate for the preview and screenshots). [band]: how many band members are on the network now.
 * An option over its limit shows off, with the reason, and the others still work.
 */
@Composable
fun ShareOptions(
    songs: Int,
    online: Boolean,
    onQr: (() -> Unit)?,
    onInternet: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    band: Int = 0,
    onBand: (withSongs: Boolean, wifiOnly: Boolean) -> Unit = { _, _ -> },
    internetOn: Boolean = true,   // essential mode (T19): no sending over the internet and no "no internet" notice
    limits: ShareLimits = ShareLimits(lists = 1, songs = songs, setlists = onQr != null),
) {
    var withSongs by rememberSaveable { mutableStateOf(true) }
    // only who is on this Wi-Fi, nothing over the internet (user, 22/11): a band all in one room, or a setlist kept off the
    // server. The last choice is kept on this device (user, 22/11)
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
    var wifiOnly by rememberSaveable { mutableStateOf(prefs.getBoolean(KEY_WIFI_ONLY, false)) }
    val bandOk = br.app.stagebook.domain.BandContent.bandFits(limits.lists)
    val songsGoing = if (withSongs) limits.songs else 0
    val internetOk = br.app.stagebook.domain.BandContent.internetFits(limits.lists, songsGoing)
    // the songs' PDFs go over the internet as attachments when they fit its budget; otherwise the songs go without and the
    // hint says why, with the numbers. When they go, the hint says they last only a few hours there (user, 22/11)
    val pdfSizes = if (withSongs) limits.pdfSizes else emptyList()
    val pdfFits = pdfSizes.isNotEmpty() && br.app.stagebook.domain.BandContent.internetPdfsFit(pdfSizes)
    val pdfLeftOut = pdfSizes.isNotEmpty() && !pdfFits && internetOk
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.share_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Spacing.s))
        // band on the network: arrives by itself for band members on this Wi-Fi (no words, no QR)
        if (band > 0) {
            ShareOption(
                // no number: with internet it was every band member, on this Wi-Fi or not, and read as "N connected"
                AppIcons.Group, stringResource(R.string.share_band_send),
                if (!bandOk) stringResource(R.string.share_band_limit)
                // the PDFs go to who is on this network; a band member far away gets the song through the internet without it
                else if (pdfSizes.sum() > br.app.stagebook.domain.BandContent.PDF_PACKAGE_BYTES) stringResource(R.string.share_band_hint) + " " + stringResource(
                    R.string.share_band_pdf_budget,
                    ((pdfSizes.sum() + MEGABYTE - 1) / MEGABYTE).toInt(), (br.app.stagebook.domain.BandContent.PDF_PACKAGE_BYTES / MEGABYTE).toInt(),
                ) + " " + stringResource(R.string.share_band_pdf_note, br.app.stagebook.domain.BandContent.INTERNET_PDF_HOURS)
                else if (pdfSizes.isNotEmpty()) stringResource(R.string.share_band_hint) + " " + stringResource(R.string.share_band_pdf_note, br.app.stagebook.domain.BandContent.INTERNET_PDF_HOURS)
                else stringResource(R.string.share_band_hint),
                enabled = bandOk,
            ) { onBand(withSongs, wifiOnly && internetOn) }
            // with the internet off (essential mode) it is Wi-Fi only already
            if (internetOn) SwitchRow(
                stringResource(R.string.share_band_wifi_only),
                wifiOnly,
                { wifiOnly = it; prefs.edit().putBoolean(KEY_WIFI_ONLY, it).apply() },
                detail = stringResource(R.string.share_band_wifi_only_hint),
            )
        }
        // QR on screen: only in a setlist (it carries only the titles; loose songs don't fit in a QR)
        onQr?.let { ShareOption(AppIcons.QrCode, stringResource(R.string.share_qr), stringResource(R.string.share_qr_hint), onClick = it) }
        if (!internetOn) Unit
        else if (online) {
            ShareOption(
                AppIcons.Public, stringResource(R.string.share_internet),
                if (pdfLeftOut) pdfLimitText(pdfSizes)
                else if (internetOk && pdfFits) stringResource(R.string.share_internet_pdf_fits, br.app.stagebook.domain.BandContent.INTERNET_PDF_HOURS)
                else if (internetOk) stringResource(R.string.share_internet_hint)
                else stringResource(if (limits.setlists && withSongs) R.string.share_internet_limit_titles else R.string.share_internet_limit),
                enabled = internetOk,
            ) { onInternet(withSongs) }
        } else {
            Text(stringResource(if (onQr != null) R.string.share_offline else R.string.share_offline_songs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // in a setlist you can send only the titles (band and internet); loose songs always go whole
        if (limits.setlists && ((online && internetOn) || band > 0)) {
            SwitchRow(
                pluralStringResource(R.plurals.share_with_songs, songs, songs),
                withSongs,
                { withSongs = it },
                Modifier.padding(top = Spacing.s),
                detail = stringResource(R.string.share_with_songs_hint),
            )
        }
    }
}

private const val MEGABYTE = 1024L * 1024
private const val PREFS = "share"
private const val KEY_WIFI_ONLY = "wifi_only"

/** Why the PDFs don't go over the internet, in numbers: what they add up to, what a send takes, what one PDF may be. */
@Composable
internal fun pdfLimitText(pdfSizes: List<Long>): String = stringResource(
    R.string.share_internet_pdf_limit,
    ((pdfSizes.sum() + MEGABYTE - 1) / MEGABYTE).toInt(),
    (br.app.stagebook.domain.BandContent.INTERNET_PDF_BYTES / MEGABYTE).toInt(),
    (br.app.stagebook.domain.BandContent.MAX_PDF_BYTES / MEGABYTE).toInt(),
)

@Composable
private fun ShareOption(icon: ImageVector, title: String, hint: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = enabled, onClick = onClick).padding(vertical = Spacing.s, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            // off: the hint says why (over this way's limit)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
        }
    }
}

// sending, the ready code (with "Send in a message") or the error
@Composable
fun CloudDialog(cloud: CloudUi, onDismiss: () -> Unit, onShareCode: (CloudUi.Sent) -> Unit, onCopyCode: (String) -> Unit) {
    br.app.stagebook.ui.components.FollowBusyWhile()
    AlertDialog(
        onDismissRequest = { if (cloud != CloudUi.Sending) onDismiss() },
        title = {
            Text(
                stringResource(
                    when (cloud) {
                        CloudUi.Sending -> R.string.share_sending
                        is CloudUi.Sent -> R.string.share_sent
                        CloudUi.Failed -> R.string.share_failed
                    },
                ),
            )
        },
        text = {
            when (cloud) {
                CloudUi.Sending -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                CloudUi.Failed -> Text(stringResource(R.string.share_failed_text), style = MaterialTheme.typography.bodyLarge)
                is CloudUi.Sent -> CodeBox(cloud, onCopy = { onCopyCode(ShareCode.display(cloud.code)) })
            }
        },
        confirmButton = {
            if (cloud is CloudUi.Sent) TextButton(onClick = { onShareCode(cloud) }) { Text(stringResource(R.string.share_send_code)) }
            else if (cloud == CloudUi.Failed) TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
        dismissButton = { if (cloud is CloudUi.Sent) TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/**
 * The big code (to read out) with Copy right beside it (icon only), then its QR, smaller, for whoever prefers a photo
 * or "Scan QR" (user's layout of 30/10: the words come first, the title says "type"), and what went along.
 */
@Composable
fun CodeBox(sent: CloudUi.Sent, onCopy: () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SelectionContainer {
                Text(ShareCode.display(sent.code), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onCopy) { Icon(AppIcons.Copy, stringResource(R.string.share_copy)) }
        }
        sent.qr?.let { img ->
            Image(
                bitmap = img,
                contentDescription = stringResource(R.string.share_code_qr),
                modifier = Modifier.widthIn(max = 200.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small).background(Color.White),
            )
            Text(stringResource(R.string.share_qr_or), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // "Sending 0 songs" read wrong when the songs aren't carried (user, 02/11): titles only
        Text(
            if (sent.songs > 0) pluralStringResource(R.plurals.share_sent_songs, sent.songs, sent.songs) else stringResource(R.string.share_sent_titles),
            style = MaterialTheme.typography.bodyMedium,
        )
        sent.joined.forEach { name ->
            Text(stringResource(R.string.share_joined, name), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (sent.skipped > 0) {
            Text(pluralStringResource(R.plurals.share_skipped, sent.skipped, sent.skipped), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Text(stringResource(R.string.share_sent_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


