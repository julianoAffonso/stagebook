package br.app.stagebook.ui.songs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import br.app.stagebook.R
import br.app.stagebook.ui.components.AppIcons
import br.app.stagebook.ui.components.DarkPreview
import br.app.stagebook.ui.components.LightPreview
import br.app.stagebook.ui.components.PreviewSurface
import br.app.stagebook.ui.components.songCountText
import br.app.stagebook.ui.setlists.dayText
import br.app.stagebook.ui.theme.Spacing

/**
 * Which setlist the checked songs go into, or a new one: a sheet from the bottom, as Share's (user, 29/11: the window
 * in the middle of the screen, with a card for each setlist, read badly).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPickSheet(sets: List<SetPick>, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    br.app.stagebook.ui.components.FollowBusyWhile()
    ModalBottomSheet(onDismissRequest = onDismiss) { SetPickOptions(sets, onPick, Modifier.padding(bottom = Spacing.l)) }
}

/** The sheet's content (separate for the preview and screenshots): "New setlist", then each setlist with its songs and day. */
@Composable
fun SetPickOptions(sets: List<SetPick>, onPick: (String?) -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales.get(0)
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.m).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.songs_add_to_set_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Spacing.s))
        SetPickRow(AppIcons.Add, stringResource(R.string.sets_new), "", accent = true) { onPick(null) }
        if (sets.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
        sets.forEach { s ->
            // as the setlist's card on its own tab: how many songs and the show's day
            SetPickRow(AppIcons.QueueMusic, s.name, listOfNotNull(songCountText(s.count), dayText(s.date, locale)).joinToString(" · ")) { onPick(s.id) }
        }
    }
}

@Composable
private fun SetPickRow(icon: ImageVector, title: String, hint: String, accent: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick).padding(vertical = Spacing.s, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(icon, null, tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val previewSets = listOf(SetPick("1", "Show de sábado", 12, "2026-11-28"), SetPick("2", "Casamento", 20, ""))

@LightPreview
@Composable
private fun SetPickOptionsLightPreview() = PreviewSurface(dark = false) { SetPickOptions(previewSets, {}) }

@DarkPreview
@Composable
private fun SetPickOptionsDarkPreview() = PreviewSurface(dark = true) { SetPickOptions(previewSets, {}) }
