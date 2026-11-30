package br.app.stagebook.ui.setlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import br.app.stagebook.R
import br.app.stagebook.ui.components.AppIcons
import br.app.stagebook.ui.components.DarkPreview
import br.app.stagebook.ui.components.LightPreview
import br.app.stagebook.ui.components.PreviewSurface
import br.app.stagebook.ui.theme.Spacing

/**
 * The ways to get the songs a received setlist is missing, in a sheet from the bottom (user, 30/11: they were up to
 * three buttons stacked at the end of the review list). Only the ways there are show: the band when someone is on the
 * network ([band] devices), the sender online when they are in the band ([internetFrom]), the sites always.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissingSheet(
    titles: List<String>,
    band: Int,
    asking: Boolean,
    internetFrom: String?,
    canImport: Boolean,
    onAskBand: () -> Unit,
    onAskInternet: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    br.app.stagebook.ui.components.FollowBusyWhile()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        MissingOptions(titles, band, asking, internetFrom, canImport, onAskBand, onAskInternet, onImport, Modifier.padding(bottom = Spacing.l))
    }
}

/** The sheet's content (separate for the preview and the screenshots). */
@Composable
fun MissingOptions(
    titles: List<String>,
    band: Int,
    asking: Boolean,
    internetFrom: String?,
    canImport: Boolean,
    onAskBand: () -> Unit,
    onAskInternet: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.m).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(pluralStringResource(R.plurals.scan_get_missing, titles.size, titles.size), style = MaterialTheme.typography.titleLarge)
        Text(
            titles.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = Spacing.s),
        )
        MissingWays(band, asking, internetFrom, canImport, onAskBand, onAskInternet, onImport)
    }
}

/**
 * The ways themselves, one row each with its icon and what it does: the same rows wherever songs are missing (the
 * review of a received setlist, and "Missing on this device" of who follows the band).
 */
@Composable
fun MissingWays(
    band: Int,
    asking: Boolean,
    internetFrom: String?,
    canImport: Boolean,
    onAskBand: () -> Unit,
    onAskInternet: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
    internetEnabled: Boolean = true,   // off while a request to the sender is on its way
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (band > 0) MissingRow(
            AppIcons.Group, if (asking) stringResource(R.string.scan_asking_band) else pluralStringResource(R.plurals.scan_ask_band, band, band),
            "", enabled = !asking, onClick = onAskBand,
        )
        if (internetFrom != null) MissingRow(
            AppIcons.Public, stringResource(R.string.scan_ask_internet, internetFrom), stringResource(R.string.scan_ask_internet_detail),
            enabled = internetEnabled, onClick = onAskInternet,
        )
        MissingRow(AppIcons.Download, stringResource(R.string.scan_import_sites), stringResource(R.string.scan_import_sites_detail), enabled = canImport, onClick = onImport)
    }
}

@Composable
private fun MissingRow(icon: ImageVector, title: String, hint: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f).padding(vertical = Spacing.s, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MissingOptionsSample() = MissingOptions(listOf("Hazard", "Tempo Perdido", "Wild Horses"), band = 2, asking = false, internetFrom = "Ana", canImport = true, {}, {}, {})

@LightPreview
@Composable
private fun MissingOptionsLightPreview() = PreviewSurface(dark = false) { MissingOptionsSample() }

@DarkPreview
@Composable
private fun MissingOptionsDarkPreview() = PreviewSurface(dark = true) { MissingOptionsSample() }
