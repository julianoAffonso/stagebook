package br.app.stagebook.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import br.app.stagebook.R
import br.app.stagebook.ui.theme.Spacing

/**
 * The strip of the import queue (the songs a received setlist was missing, one at a time): for which setlist, which
 * song and how far along, the same on the importer and on the editor (user, 30/11: the way through the missing songs
 * didn't say where it was). [content] is what that screen adds under it: the hint, Skip and Stop.
 */
@Composable
fun QueueStrip(setName: String, position: Int, total: Int, song: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.fillMaxWidth()) {
        Column {
            Column(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.queue_title, setName, position, total, song),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                content()
            }
            // how far along: the song being done counts, so the last one fills the bar
            LinearProgressIndicator(progress = { if (total <= 0) 0f else position.toFloat() / total }, modifier = Modifier.fillMaxWidth(), drawStopIndicator = {})
        }
    }
}

@Composable
private fun QueueStripSample() = QueueStrip("Show de sábado", 2, 5, "Tempo Perdido") {
    Text("Confira e salve. Depois vem a próxima.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
}

@LightPreview
@Composable
private fun QueueStripLightPreview() = PreviewSurface(dark = false) { QueueStripSample() }

@DarkPreview
@Composable
private fun QueueStripDarkPreview() = PreviewSurface(dark = true) { QueueStripSample() }
