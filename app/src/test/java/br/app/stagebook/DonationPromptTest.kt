package br.app.stagebook

import androidx.test.core.app.ApplicationProvider
import br.app.stagebook.data.DonationPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The "buy me a coffee" card rule (user, 14/12): 15th open, then every 20; "don't show again" from the 10th showing;
 *  "buy me a coffee" never stops it, "I donated" and "don't show again" do. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DonationPromptTest {
    private lateinit var prompt: DonationPrompt

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("donation", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        prompt = DonationPrompt(ctx)
    }

    private fun open(n: Int) = repeat(n) { prompt.noteAppOpen() }

    @Test fun `does not show before the 15th open`() {
        open(14)
        assertFalse(prompt.shouldShow(online = true))
        open(1)
        assertTrue("shows at the 15th open", prompt.shouldShow(online = true))
    }

    @Test fun `offline never shows`() {
        open(40)
        assertFalse(prompt.shouldShow(online = false))
    }

    @Test fun `after showing, waits another 20 opens`() {
        open(15)
        assertTrue(prompt.shouldShow(online = true))
        prompt.noteShown()
        assertFalse("hidden right after", prompt.shouldShow(online = true))
        open(19)
        assertFalse("still waiting at 34 opens", prompt.shouldShow(online = true))
        open(1)
        assertTrue("shows again at 35 opens", prompt.shouldShow(online = true))
    }

    @Test fun `offers I donated only after buy me a coffee was tapped`() {
        open(15)
        assertFalse(prompt.offerDonated())
        prompt.noteBuyTapped()
        assertTrue(prompt.offerDonated())
    }

    @Test fun `buy me a coffee does not stop the card`() {
        open(15); prompt.noteShown(); prompt.noteBuyTapped()
        open(20)
        assertTrue("still comes back after tapping buy me a coffee", prompt.shouldShow(online = true))
    }

    @Test fun `offers do not show again from the tenth showing`() {
        // nine showings: not offered yet
        repeat(9) { prompt.noteShown() }
        assertFalse(prompt.offerNeverAgain())
        prompt.noteShown()
        assertTrue("offered from the 10th showing", prompt.offerNeverAgain())
    }

    @Test fun `I donated or dont show again stops it for good`() {
        open(40)
        prompt.hideForever()
        assertFalse(prompt.shouldShow(online = true))
        open(40)
        assertFalse("stays hidden no matter how many opens", prompt.shouldShow(online = true))
    }
}
