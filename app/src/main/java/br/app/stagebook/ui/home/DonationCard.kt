package br.app.stagebook.ui.home

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.stagebook.R
import br.app.stagebook.data.AppLinks

/**
 * The "buy me a coffee" card. It lives on the list (HomeScreen), so it never shows on stage; the caller leaves it out
 * while the list is pinned beside the stage. Rule and counting: [DonationPrompt][br.app.stagebook.data.DonationPrompt].
 */
@Composable
fun DonationCard(vm: DonationViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    when (val s = state) {
        is DonationViewModel.State.Ask -> AlertDialog(
            onDismissRequest = vm::onNotNow,
            title = { Text(stringResource(R.string.donate_title)) },
            text = { Text(stringResource(R.string.donate_text), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, AppLinks.DONATE.toUri())) }
                        vm.onBuyCoffee()
                    }) { Text(stringResource(R.string.about_donate)) }
                    if (s.offerDonated) TextButton(onClick = vm::onDonated) { Text(stringResource(R.string.donate_done)) }
                    if (s.offerNeverAgain) TextButton(onClick = vm::onNeverAgain) { Text(stringResource(R.string.donate_never)) }
                }
            },
            dismissButton = { TextButton(onClick = vm::onNotNow) { Text(stringResource(R.string.donate_later)) } },
        )
        DonationViewModel.State.Thanks -> AlertDialog(
            onDismissRequest = vm::onThanksClose,
            text = { Text(stringResource(R.string.donate_thanks), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = vm::onThanksClose) { Text(stringResource(R.string.action_ok)) } },
        )
        DonationViewModel.State.Hidden -> Unit
    }
}
