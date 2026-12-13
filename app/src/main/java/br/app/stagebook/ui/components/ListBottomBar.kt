package br.app.stagebook.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import br.app.stagebook.ui.theme.Spacing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The bar under a list of the drawer: what adds to the list at the start ([add], the + menu) and the checklist that
 * turns the boxes on at the end, lit while [selecting]. The songs' list and the setlists' use it (audit 22/11: two copies).
 */
@Composable
fun ListBottomBar(
    selecting: Boolean, selectLabel: String, onSelect: () -> Unit, modifier: Modifier = Modifier,
    selectText: String? = null,   // written beside the checklist: what the boxes are for, for who doesn't read icons (user, 13/12)
    add: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        add()
        Spacer(Modifier.weight(1f))
        val tint = if (selecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        if (selectText == null) IconButton(onClick = onSelect) { Icon(AppIcons.Checklist, selectLabel, tint = tint) }
        else androidx.compose.material3.TextButton(onClick = onSelect) {
            Icon(AppIcons.Checklist, selectLabel, tint = tint)   // the name it always had, for a screen reader
            androidx.compose.material3.Text(selectText, Modifier.padding(start = Spacing.s), color = tint, maxLines = 1)
        }
    }
}

@LightPreview
@Composable
private fun ListBottomBarLightPreview() = PreviewSurface(dark = false) {
    ListBottomBar(selecting = false, selectLabel = "Selecionar", onSelect = {}) { IconButton({}) { Icon(AppIcons.Add, "Novo") } }
}

@DarkPreview
@Composable
private fun ListBottomBarDarkPreview() = PreviewSurface(dark = true) {
    ListBottomBar(selecting = true, selectLabel = "Selecionar", onSelect = {}) { IconButton({}) { Icon(AppIcons.Add, "Novo") } }
}
