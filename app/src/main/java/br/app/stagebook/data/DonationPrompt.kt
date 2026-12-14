package br.app.stagebook.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The gentle "buy me a coffee" card. Counts app opens, how many times the card was shown, and the two ways it ends.
 * Nothing personal, this device only (never in a backup, QR or band package). Texts in the donate_ strings.
 *
 * Rule (user, 14/12): first at the [FIRST_AT]th app open, then every [EVERY] opens, and only online, so it never shows
 * in essential mode without internet. It lives on the list (HomeScreen), so never on stage. From the [NEVER_AGAIN_AFTER]th
 * time shown it also offers "don't show again". Tapping "buy me a coffee" opens the link and the card keeps coming; from
 * the next time it also offers "I donated", which thanks and stops for good.
 */
@Singleton
class DonationPrompt @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("donation", Context.MODE_PRIVATE)

    /** A fresh app launch: one more open. */
    fun noteAppOpen() = prefs.edit { putInt(OPENS, opens() + 1) }

    /** Show the card now? Online, not finished, and the opens reached the next mark. */
    fun shouldShow(online: Boolean): Boolean =
        online && !prefs.getBoolean(DONE, false) && opens() >= nextAt()

    /** The card is on screen: count it and push the next mark [EVERY] opens ahead. */
    fun noteShown() = prefs.edit {
        putInt(SHOWN, shown() + 1)
        putInt(NEXT_AT, opens() + EVERY)
    }

    /** Tapped "buy me a coffee": from the next time, the card also offers "I donated". */
    fun noteBuyTapped() = prefs.edit { putBoolean(BUY_TAPPED, true) }

    /** "I donated" or "don't show again": the card is done for good. */
    fun hideForever() = prefs.edit { putBoolean(DONE, true) }

    /** Offer "I donated" (the link was opened at least once before). */
    fun offerDonated(): Boolean = prefs.getBoolean(BUY_TAPPED, false)

    /** Offer "don't show again" (shown enough times). */
    fun offerNeverAgain(): Boolean = shown() >= NEVER_AGAIN_AFTER

    private fun opens() = prefs.getInt(OPENS, 0)
    private fun shown() = prefs.getInt(SHOWN, 0)
    private fun nextAt() = prefs.getInt(NEXT_AT, FIRST_AT)

    private companion object {
        const val OPENS = "opens"
        const val SHOWN = "shown"
        const val NEXT_AT = "next_at"
        const val BUY_TAPPED = "buy_tapped"
        const val DONE = "done"
        const val FIRST_AT = 15
        const val EVERY = 20
        const val NEVER_AGAIN_AFTER = 10
    }
}
