package br.app.stagebook.ui.components

import android.content.res.Configuration
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.stagebook.R
import br.app.stagebook.ui.theme.Spacing
import br.app.stagebook.ui.theme.StagebookTheme
import kotlinx.coroutines.delay

/**
 * The app's own on-screen keyboard (user, 13/12). A Bluetooth page pedal is a keyboard to Android, which then hides the
 * on-screen one, and an app cannot ask for it back: with the pedal on, nothing could be typed, in the search or anywhere.
 * This one shows only then, with a "physical keyboard" connected and a text field of this window in focus, and only
 * while Android's own is not showing. With no pedal nothing here runs: Android's keyboard is the one.
 *
 * Simple on purpose: the usual QWERTY, the digits, space, erase and Enter; holding a letter offers its accents
 * (Portuguese and Spanish); a field of several lines (the lyrics and chords) also gets a row with what a chart uses.
 * It writes through the focused field's own input connection, as Android's keyboard does, so the cursor, the selection
 * and every kind of field work with no change to them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnKeyboardHost(modifier: Modifier = Modifier, hideKey: Boolean = true) {
    val config = LocalConfiguration.current
    val hard = LocalHardKeyboard.current
        ?: (config.keyboard != Configuration.KEYBOARD_NOKEYS && config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES)
    if (!hard) return
    val view = LocalView.current
    val focus = LocalFocusManager.current
    // whether a text field of this window has the focus, and if it takes several lines. Looked at a few times a second,
    // and only while a physical keyboard is connected: Compose doesn't tell a window that one of its fields got the focus
    var field by remember(view) { mutableStateOf<Boolean?>(null) }   // null: no field; else "several lines"
    // closed by its own key: it stays away until the field loses the focus (the focus doesn't always leave when asked to,
    // Android gives it back to the first field of the window)
    var hidden by remember(view) { mutableStateOf(false) }
    LaunchedEffect(view) {
        var turn = 0
        while (true) {
            val editing = view.onCheckIsTextEditor()
            if (!editing) { field = null; hidden = false }
            else if (field == null || turn % KIND_EVERY == 0) field = FieldInput.multiLine(view)
            turn++
            delay(POLL_MS)
        }
    }
    val multiLine = field ?: return
    if (hidden) return
    if (WindowInsets.isImeVisible) return   // Android's own keyboard is up (a real keyboard with "show on-screen" on): one is enough
    OwnKeyboard(
        multiLine = multiLine,
        onText = { FieldInput.commit(view, it) },
        onBackspace = { FieldInput.backspace(view) },
        onEnter = { FieldInput.enter(view) },
        onHide = { hidden = true; focus.clearFocus(force = true) }.takeIf { hideKey },
        modifier = modifier,
    )
}

/**
 * [content] with the own keyboard under it, for a window of its own (a dialog with a text field): the app's main window
 * already has the keyboard at its bottom, and a dialog is another window, which that one doesn't see. Anywhere else this
 * is only [content]. No key to hide it: the dialog has its own buttons, and its field keeps the focus.
 */
@Composable
fun WithOwnKeyboard(content: @Composable () -> Unit) {
    val inDialog = LocalView.current.parent is androidx.compose.ui.window.DialogWindowProvider
    if (!inDialog) return content()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        content()
        OwnKeyboardHost(hideKey = false)
    }
}

/** A physical keyboard is connected (null: ask Android). The tests say so without a device. */
val LocalHardKeyboard = staticCompositionLocalOf<Boolean?> { null }

/** What the own keyboard does to the focused text field of a window, through the field's input connection. */
internal object FieldInput {
    private inline fun <T> with(view: View, action: (InputConnection, EditorInfo) -> T): T? {
        val info = EditorInfo()
        val connection = runCatching { view.onCreateInputConnection(info) }.getOrNull() ?: return null
        return try { action(connection, info) } finally { runCatching { connection.closeConnection() } }
    }

    private fun EditorInfo.multiLine() = inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0

    fun multiLine(view: View): Boolean = with(view) { _, info -> info.multiLine() } ?: false

    fun commit(view: View, text: String) { with(view) { c, _ -> c.commitText(text, 1) } }

    /** Erases the selection, or the character before the cursor. */
    fun backspace(view: View) {
        with(view) { c, _ -> if (c.getSelectedText(0).isNullOrEmpty()) c.deleteSurroundingText(1, 0) else c.commitText("", 1) }
    }

    /** A new line in a field of several lines; the field's own action (search, done) in the others. */
    fun enter(view: View) {
        with(view) { c, info ->
            if (info.multiLine()) c.commitText("\n", 1)
            else c.performEditorAction((info.imeOptions and EditorInfo.IME_MASK_ACTION).takeIf { it != EditorInfo.IME_ACTION_UNSPECIFIED } ?: EditorInfo.IME_ACTION_DONE)
        }
    }
}

const val OWN_KEYBOARD_TAG = "own_keyboard"

/** The keyboard itself: what it draws and what each key says, with nothing of Android in it (previews and tests). */
@Composable
fun OwnKeyboard(multiLine: Boolean, onText: (String) -> Unit, onBackspace: () -> Unit, onEnter: () -> Unit, onHide: (() -> Unit)?, modifier: Modifier = Modifier) {
    var shift by remember { mutableStateOf(false) }
    var accents by remember { mutableStateOf<List<String>?>(null) }   // the letter held: its accents take the digits' row
    fun cased(s: String) = if (shift) s.uppercase() else s
    fun type(s: String) { onText(cased(s)); shift = false; accents = null }
    Surface(modifier.fillMaxWidth().testTag(OWN_KEYBOARD_TAG), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            KeyRow {
                val held = accents
                if (held == null) DIGITS.forEach { d -> Key(d, { type(d) }) }
                else {
                    held.forEach { a -> Key(cased(a), { type(a) }) }
                    Key(icon = AppIcons.Close, name = stringResource(R.string.action_close), onClick = { accents = null })
                }
            }
            // what a chart is written with, only where a chart is written (the lyrics and chords field)
            if (multiLine) KeyRow { CHART.forEach { s -> Key(s, { onText(s) }) } }
            KeyRow { ROW_1.forEach { k -> Key(cased(k), { type(k) }, onHold = ACCENTS[k]?.let { { accents = it } }) } }
            KeyRow { ROW_2.forEach { k -> Key(cased(k), { type(k) }, onHold = ACCENTS[k]?.let { { accents = it } }) } }
            KeyRow {
                Key(icon = AppIcons.ArrowUp, name = stringResource(R.string.keyboard_shift), onClick = { shift = !shift }, weight = WIDE, lit = shift)
                ROW_3.forEach { k -> Key(cased(k), { type(k) }, onHold = ACCENTS[k]?.let { { accents = it } }) }
                Key("⌫", onBackspace, name = stringResource(R.string.keyboard_erase), weight = WIDE)
            }
            KeyRow {
                if (onHide != null) Key(icon = AppIcons.ExpandMore, name = stringResource(R.string.keyboard_hide), onClick = onHide, weight = WIDE)
                Key(",", { onText(",") })
                Key(" ", { onText(" ") }, name = stringResource(R.string.keyboard_space), weight = SPACE)
                Key(".", { onText(".") })
                Key("-", { onText("-") })
                Key("⏎", onEnter, name = stringResource(R.string.keyboard_enter), weight = WIDE)
            }
        }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KEY_GAP), content = content)

@Composable
private fun RowScope.Key(
    label: String = "", onClick: () -> Unit, name: String? = null, onHold: (() -> Unit)? = null, weight: Float = 1f,
    icon: ImageVector? = null, lit: Boolean = false,
) {
    Box(
        Modifier.weight(weight).height(KEY_HEIGHT).clip(RoundedCornerShape(KEY_CORNER))
            .background(if (lit) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onHold)
            .let { m -> if (name != null) m.semantics { contentDescription = name } else m },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
        else Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

private val DIGITS = "1234567890".map { it.toString() }
private val ROW_1 = "qwertyuiop".map { it.toString() }
private val ROW_2 = "asdfghjkl".map { it.toString() }
private val ROW_3 = "zxcvbnm".map { it.toString() }
// chords in brackets, sharps, slash chords, repeats in parentheses, bars, ChordPro's braces and colon
private val CHART = listOf("[", "]", "#", "/", "(", ")", "|", "{", "}", ":", "+", "°")
// the accents of Portuguese and Spanish, by the letter that is held
private val ACCENTS = mapOf(
    "a" to listOf("á", "à", "â", "ã"), "e" to listOf("é", "ê"), "i" to listOf("í"), "o" to listOf("ó", "ô", "õ"),
    "u" to listOf("ú", "ü"), "c" to listOf("ç"), "n" to listOf("ñ"),
)
private val KEY_HEIGHT = 44.dp
private val KEY_GAP = 4.dp
private val KEY_CORNER = 8.dp
private const val WIDE = 1.5f
private const val SPACE = 4.5f
private const val POLL_MS = 250L
private const val KIND_EVERY = 4   // the field's kind is read again about once a second (the focus may have moved to another field)

@LightPreview
@Composable
private fun OwnKeyboardLightPreview() = StagebookTheme(darkTheme = false) { OwnKeyboard(true, {}, {}, {}, {}) }

@DarkPreview
@Composable
private fun OwnKeyboardDarkPreview() = StagebookTheme(darkTheme = true) { OwnKeyboard(false, {}, {}, {}, {}) }
