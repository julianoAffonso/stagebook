package br.app.stagebook.ui.home

import androidx.lifecycle.ViewModel
import br.app.stagebook.data.Connectivity
import br.app.stagebook.data.DonationPrompt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Drives the "buy me a coffee" card on the list (see [DonationPrompt]). */
@HiltViewModel
class DonationViewModel @Inject constructor(
    private val prompt: DonationPrompt,
    private val connectivity: Connectivity,
) : ViewModel() {

    sealed interface State {
        data object Hidden : State
        data class Ask(val offerDonated: Boolean, val offerNeverAgain: Boolean) : State
        data object Thanks : State
    }

    private val _state = MutableStateFlow<State>(State.Hidden)
    val state: StateFlow<State> = _state

    init { evaluate() }

    /** The list appeared: show the card if it's due. Only once (the mark then moves ahead), never while offline. */
    private fun evaluate() {
        if (_state.value != State.Hidden) return
        if (prompt.shouldShow(connectivity.isOnline())) {
            prompt.noteShown()
            _state.value = State.Ask(prompt.offerDonated(), prompt.offerNeverAgain())
        }
    }

    /** Opened the link (the caller opens it): the card closes and comes back next cycle, then with "I donated". */
    fun onBuyCoffee() {
        prompt.noteBuyTapped()
        _state.value = State.Hidden
    }

    fun onNotNow() { _state.value = State.Hidden }

    fun onDonated() {
        prompt.hideForever()
        _state.value = State.Thanks
    }

    fun onNeverAgain() {
        prompt.hideForever()
        _state.value = State.Hidden
    }

    fun onThanksClose() { _state.value = State.Hidden }
}
