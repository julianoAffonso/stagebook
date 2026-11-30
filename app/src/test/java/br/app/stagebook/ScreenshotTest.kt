@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

package br.app.stagebook

import br.app.stagebook.R
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.padding
import br.app.stagebook.ui.theme.Spacing
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onAllNodesWithText
import com.github.takahirom.roborazzi.captureRoboImage
import br.app.stagebook.data.model.Look
import br.app.stagebook.domain.PedalAction
import br.app.stagebook.ui.editor.EditorMode
import br.app.stagebook.ui.importer.ImportScreen
import br.app.stagebook.ui.importer.ImportUiState
import br.app.stagebook.ui.editor.SongEditorScreen
import br.app.stagebook.ui.editor.SongEditorUiState
import br.app.stagebook.ui.drawer.DrawerFrame
import br.app.stagebook.ui.home.HomeTab
import br.app.stagebook.domain.SetlistShow
import br.app.stagebook.ui.setlists.SetItemUi
import br.app.stagebook.ui.setlists.SetlistDetailScreen
import br.app.stagebook.ui.setlists.SetlistDetailUiState
import br.app.stagebook.ui.setlists.SetlistRowUi
import br.app.stagebook.ui.setlists.SetlistsScreen
import br.app.stagebook.ui.setlists.SetlistsUiState
import br.app.stagebook.ui.settings.PedalKeyUi
import br.app.stagebook.ui.settings.SettingsActions
import br.app.stagebook.ui.settings.SettingsScreen
import br.app.stagebook.ui.settings.SettingsSection
import br.app.stagebook.ui.settings.SettingsUiState
import br.app.stagebook.ui.songs.SongRowUi
import br.app.stagebook.ui.songs.SongsScreen
import br.app.stagebook.ui.songs.SongsUiState
import br.app.stagebook.ui.band.goNow
import br.app.stagebook.ui.band.waiting
import br.app.stagebook.ui.stage.StageScreen
import br.app.stagebook.ui.stage.StageSong
import br.app.stagebook.ui.stage.StageUiState
import br.app.stagebook.ui.theme.StagebookTheme
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertTrue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background

/**
 * Screenshots to check the look without a device: `./gradlew recordRoborazziDebug` saves to
 * app/build/outputs/roborazzi. Tablet = Fire HD 10 in landscape; phone = S26.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = TABLET, application = android.app.Application::class)
class ScreenshotTest {
    // the captures folder (T39) runs these again with the app in English: -PshotsLang=en switches the language before
    // anything is drawn
    @get:Rule(order = 0) val language = org.junit.rules.TestRule { base, _ ->
        object : org.junit.runners.model.Statement() {
            override fun evaluate() {
                SHOTS_LANG?.let { org.robolectric.RuntimeEnvironment.setQualifiers("+$it") }
                base.evaluate()
            }
        }
    }
    @get:Rule(order = 1) val compose = createComposeRule()

    private val songs = SongsUiState(
        loading = false,
        songs = listOf(
            SongRowUi("1", "Hazard", "Richard Marx", songKey = "A", bpm = 76),
            SongRowUi("2", s("Malandragem"), s("Cássia Eller"), songKey = "G", bpm = 96, capo = 2),
            SongRowUi("3", s("Tempo Perdido"), s("Legião Urbana"), songKey = "C", bpm = 118, hasTrack = true),
            SongRowUi("4", "Wild Horses", "The Rolling Stones", songKey = "G", bpm = 70),
            SongRowUi("5", s("Por Enquanto"), s("Legião Urbana"), songKey = "D"),
        ),
        total = 5,
        tags = listOf(s("Internacional"), s("Nacional")),
    )
    private val set = SetlistDetailUiState(
        loading = false,
        name = s("Show de sábado"),
        // lengths for the sets' minutes (user, 22/11); the last one has none, to show how that reads
        items = songs.songs.mapIndexed { i, it -> SetItemUi(it.id, it.id, it.title, it.subtitle, false, it.songKey, it.bpm, it.capo, it.hasTrack, seconds = listOf(321, 264, 300, 341, 0)[i]) },
    )
    // mid show: two songs played, the third on stage and the fourth next
    private val setShow = set.copy(
        items = set.items.mapIndexed { i, it -> it.copy(state = listOf(SetlistShow.State.PLAYED, SetlistShow.State.PLAYED, SetlistShow.State.NOW, SetlistShow.State.NEXT).getOrElse(i) { SetlistShow.State.NONE }) },
        anyPlayed = true,
    )
    private val lyrics = s("[Verse 1]\nPrimeira linha da letra de exemplo\nSegunda linha ==um pouco mais comprida== que a outra\nTerceira linha\n\n" +
        "[Chorus]\nO refrão aparece aqui\nE repete mais uma vez\n\n[Verse 2]\nMais uma estrofe\nCom outra linha\nE a última")

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { StagebookTheme { Surface(color = MaterialTheme.colorScheme.background) { content() } } }
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    /** The library drawer as the person sees it: [content] in its frame, over the dimmed stage (87% of a phone's width, at most 420 dp). */
    @Composable
    private fun DrawerShot(tab: HomeTab, badges: Map<HomeTab, Int> = emptyMap(), content: @Composable (Modifier) -> Unit) {
        val width = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * 0.87f).dp.coerceAtMost(420.dp)
        // as in the app: the stage is behind the menu, dimmed, and on a wide screen the pin is at the top of the menu
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= br.app.stagebook.ui.theme.Sizes.pinBreakpoint.value
        Box(Modifier.fillMaxSize()) {
            StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
            Surface(Modifier.width(width).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                DrawerFrame(tab, {}, badges = badges, onPin = if (wide) ({}) else null, content = content)
            }
        }
    }

    /** A Settings group is a page of its own, full screen like the stage: the screen fills the page. */
    @Composable
    private fun SettingsPage(content: @Composable (Modifier) -> Unit) = content(Modifier.fillMaxSize())

    @Composable
    private fun Songs(modifier: Modifier = Modifier) = SongsScreen(songs, "", {}, {}, {}, {}, modifier)

    /** The first use: no stage yet, the menu opened by itself on an empty song list, the logo in both (user, 19/11). */
    @Composable
    private fun FirstUse() {
        val width = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * 0.87f).dp.coerceAtMost(420.dp)
        Box(Modifier.fillMaxSize()) {
            br.app.stagebook.ui.drawer.BaseScreen(openDrawer = false)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
            Surface(Modifier.width(width).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                DrawerFrame(HomeTab.SONGS, {}) { SongsScreen(br.app.stagebook.ui.songs.SongsUiState(loading = false), "", {}, {}, {}, {}, it) }
            }
        }
    }

    @Test fun firstUseTablet() = shoot("tablet_1_primeiro_uso") { FirstUse() }

    @Test @Config(qualifiers = PHONE)
    fun firstUsePhone() = shoot("celular_1_primeiro_uso") { FirstUse() }

    @Test fun homeSongsTablet() = shoot("tablet_1_musicas") { DrawerShot(HomeTab.SONGS) { Songs(it) } }

    // no internet: Import unavailable, with the crossed cloud and the notice
    @Test @Config(qualifiers = PHONE)
    fun homeSongsOfflinePhone() = shoot("celular_1_musicas_sem_internet") {
        DrawerShot(HomeTab.SONGS) { SongsScreen(songs, "", {}, {}, {}, {}, it, online = false) }
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneImportSites() = shoot("celular_5_ajustes_importacao") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LIBRARY) }
    }

    @Test fun settingsTabletImportSites() = shoot("tablet_5_ajustes_importacao") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LIBRARY) }
    }

    @Test @Config(qualifiers = PHONE)
    fun homeSongsFilteredPhone() = shoot("celular_1_musicas_filtradas") {
        DrawerShot(HomeTab.SONGS) {
            SongsScreen(songs.copy(songs = songs.songs.take(2), chosenTags = setOf(s("Nacional")), tags = listOf(s("Internacional"), s("Nacional"))), "", {}, {}, {}, {}, it)
        }
    }

    @Test fun homeSongsFilteredTablet() = shoot("tablet_1_musicas_filtradas") {
        DrawerShot(HomeTab.SONGS) {
            SongsScreen(songs.copy(songs = songs.songs.take(2), chosenTags = setOf(s("Nacional")), tags = listOf(s("Internacional"), s("Nacional"))), "", {}, {}, {}, {}, it)
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun homeSongsPhone() = shoot("celular_1_musicas") { DrawerShot(HomeTab.SONGS) { Songs(it) } }

    // a library long enough for the A to Z index (made-up songs): grouped as the view model groups them
    private val manySongs = run {
        val english = SHOTS_LANG?.startsWith("en") == true
        val artists = if (english) listOf("The Made-Ups", "Imaginary Trio", "Nobody's Band", "Pretend Duo", "") else listOf(s("Banda Fictícia"), "Trio Imaginário", "Os Inventados", "Duo de Mentira", "")
        val keys = listOf("G", "Em", "C", "A", "D", "F#m", "")
        val titles = if (english) listOf(
            "7 Days of Rain", "Above the Hills", "All the Way Back", "Autumn Window", "Back Porch Light", "Blue Sunflower", "Bridge by the Mill",
            "Calm Breeze", "Corner Dance", "Cold Lighthouse", "Dirt Road", "Down the Bend", "Early Tide", "Élan of Summer",
            "Far Horizon", "Field of Paper", "Garden Gate", "High Noon Sun", "Island Song", "June Moonlight", "Long Way Round",
            "Market Night", "Morning Clear", "North Wind", "Open Window", "Paper Boat", "Quiet River", "Sand Between", "Small Hours",
            "Song of the Wind", "Too Late Not", "Under the Bridge", "Village Square", "Winter Flower", "Yard at Home", "Zigzag Bee",
        ) else listOf(
            "7 Dias de Chuva", "Água de Março Não", "Alvorada na Serra", "Aquarela do Sul", "Baile da Esquina", "Barco de Papel", "Brisa Mansa",
            "Caminho de Volta", "Canção do Vento", "Céu de Brigadeiro", "Dança das Folhas", "Depois da Curva", "Estrada de Terra", "Élan de Verão",
            "Farol Apagado", "Flor de Inverno", "Girassol Azul", "Horizonte Perto", "Ilha Pequena", "Janela Aberta", "Luar de Agosto",
            "Madrugada Clara", "Maré Cheia", "Noite de Feira", "Outro Lugar", "Pé na Areia", "Ponte Velha", "Quintal de Casa", "Rio Sem Pressa",
            "Sol de Domingo", "Tarde Demais Não", "Um Dia Qualquer", "Vento Norte", "Xote da Praça", "Zunido de Abelha",
        )
        val rows = br.app.stagebook.domain.TextKey.sorted(titles) { it }.mapIndexed { i, title ->
            SongRowUi("m$i", title, artists[i % artists.size], songKey = keys[i % keys.size], bpm = if (i % 4 == 3) 0 else 72 + i * 3, capo = if (i % 5 == 1) 2 else 0, hasTrack = i % 3 == 0)
        }
        val grouped = br.app.stagebook.domain.SongGroups.group(rows) { br.app.stagebook.domain.SongGroups.letter(it.title) }
        songs.copy(songs = grouped.rows, total = rows.size, groups = grouped.groups.map { br.app.stagebook.ui.songs.SongGroupUi(it.letter, it.first) })
    }

    // the list taken to the letter C by its index, which is on screen as while the list is scrolled
    private fun shootSongsIndex(name: String) {
        compose.setContent { StagebookTheme { Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { SongsScreen(manySongs, "", {}, {}, {}, {}, it, indexPinned = true) } } } }
        compose.onNodeWithTag("letter_index_C", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    // the list by most played (user, 19/11): each row says how many times and when, and the letters go
    private val mostPlayed = run {
        val ago = listOf(
            br.app.stagebook.domain.PlayAgo(br.app.stagebook.domain.PlayAgo.Unit.DAYS, 2), br.app.stagebook.domain.PlayAgo(br.app.stagebook.domain.PlayAgo.Unit.YESTERDAY, 1),
            br.app.stagebook.domain.PlayAgo(br.app.stagebook.domain.PlayAgo.Unit.WEEKS, 1), br.app.stagebook.domain.PlayAgo(br.app.stagebook.domain.PlayAgo.Unit.WEEKS, 3),
            br.app.stagebook.domain.PlayAgo(br.app.stagebook.domain.PlayAgo.Unit.MONTHS, 2),
        )
        val rows = manySongs.songs.mapIndexed { i, r -> val n = (i * 7) % 23; if (n == 0) r else r.copy(plays = n, ago = ago[i % ago.size]) }
            .sortedByDescending { it.plays }
        manySongs.copy(songs = rows, groups = emptyList(), order = br.app.stagebook.domain.SongOrder.MOST)
    }

    @Test fun homeSongsMostPlayedTablet() = shoot("tablet_1_musicas_mais_tocadas") { DrawerShot(HomeTab.SONGS) { SongsScreen(mostPlayed, "", {}, {}, {}, {}, it) } }

    @Test @Config(qualifiers = PHONE)
    fun homeSongsMostPlayedPhone() = shoot("celular_1_musicas_mais_tocadas") { DrawerShot(HomeTab.SONGS) { SongsScreen(mostPlayed, "", {}, {}, {}, {}, it) } }

    @Test fun homeSongsIndexTablet() = shootSongsIndex("tablet_1_musicas_indice")

    @Test @Config(qualifiers = PHONE)
    fun homeSongsIndexPhone() = shootSongsIndex("celular_1_musicas_indice")

    @Test fun setlistsTablet() = shoot("tablet_2_setlists") {
        DrawerShot(HomeTab.SETLISTS) {
            SetlistsScreen(SetlistsUiState(false, listOf(SetlistRowUi("1", s("Show de sábado"), 5, "2026-11-14"), SetlistRowUi("2", "18/10/2026 20:30", 6, "2026-10-18"))), {}, {}, {}, {}, it)
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun setlistsPhone() = shoot("celular_2_setlists") {
        DrawerShot(HomeTab.SETLISTS) {
            SetlistsScreen(SetlistsUiState(false, listOf(SetlistRowUi("1", s("Show de sábado"), 5, "2026-11-14"), SetlistRowUi("2", "18/10/2026 20:30", 6, "2026-10-18"))), {}, {}, {}, {}, it)
        }
    }

    // the setlist's own screen is the edit (the pencil on its card): a handle and a remove button on every row, with the
    // key, tempo, capo and backing track kept on each; where the show is lives on the stage's panel
    @Test fun setlistDetailTablet() = shoot("tablet_3_setlist") {
        DrawerShot(HomeTab.SETLISTS) { SetlistDetailScreen(set, null, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, modifier = it) }
    }

    @Test @Config(qualifiers = PHONE)
    fun setlistDetailPhone() = shoot("celular_3_setlist") {
        DrawerShot(HomeTab.SETLISTS) { SetlistDetailScreen(set, null, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, modifier = it) }
    }

    // a break in the setlist: its row between the songs, the two blocks and the count under the name
    @Test fun setlistBreakTablet() = shoot("tablet_3_setlist_intervalo") { SetlistBreak() }

    @Test @Config(qualifiers = PHONE)
    fun setlistBreakPhone() = shoot("celular_3_setlist_intervalo") { SetlistBreak() }

    @Composable
    private fun SetlistBreak() = DrawerShot(HomeTab.SETLISTS) {
        // in editing, where the break is put: the handles, the remove buttons and the Songs and Break buttons at the top
        SetlistDetailScreen(set.copy(breaks = listOf(3)), null, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, modifier = it, startEditing = true)
    }

    // the break on stage, twelve and a half minutes in, with the song that comes next
    @Test fun stageBreakTablet() = shoot("tablet_6_palco_intervalo") { StageBreak() }

    @Test @Config(qualifiers = PHONE)
    fun stageBreakPhone() = shoot("celular_7_palco_intervalo") { StageBreak() }

    @Composable
    private fun StageBreak() {
        val since = androidx.compose.runtime.remember { System.currentTimeMillis() - 750_000L }
        StageScreen(
            stage.copy(songs = listOf(stage.songs[0], StageSong(s("Malandragem"), s("Cássia Eller · 1994"), "{key: G}\n$lyrics", false)), live = true, breaks = listOf(1)),
            0, 0, { _, _ -> }, onBack = {}, breakSince = since,
        )
    }

    // setlist journey (user, 01/11): list, select, inside, select songs, add songs with the tag filter, add from Songs
    private val sets = SetlistsUiState(false, listOf(SetlistRowUi("1", s("Show de sábado"), 5, "2026-11-14"), SetlistRowUi("2", "18/10/2026 20:30", 6, "2026-10-18"), SetlistRowUi("3", s("Casamento"), 22, "2026-10-03")))

    private fun journey(name: String, content: @Composable () -> Unit, then: () -> Unit = {}) {
        compose.setContent { StagebookTheme { Surface(color = MaterialTheme.colorScheme.background) { content() } } }
        then()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun setlistJourney1List() = journey("jornada_setlist_1_lista", { DrawerShot(HomeTab.SETLISTS) { SetlistsScreen(sets, {}, {}, {}, {}, it) } })

    // V19: the card's ⋮ with Edit, Share, Rename and Delete (no pencil, no Lead the band)
    private fun cardMenu(name: String) = journey(name, { DrawerShot(HomeTab.SETLISTS) { SetlistsScreen(sets, {}, {}, {}, {}, it) } }) {
        compose.onAllNodesWithContentDescription(str(R.string.action_more))[1].performClick()
    }

    @Test @Config(qualifiers = PHONE)
    fun setlistJourney1bCardMenuPhone() = cardMenu("jornada_setlist_1b_menu_cartao")

    @Test fun setlistJourney1bCardMenuTablet() = cardMenu("jornada_setlist_1b_menu_cartao_tablet")

    // V18: "Lead the band" armed in the header, and the strip waiting for the setlist
    private fun armed(name: String) = journey(name, {
        androidx.compose.foundation.layout.Column {
            Box(Modifier.weight(1f)) {
                DrawerShot(HomeTab.SETLISTS) { SetlistsScreen(sets, {}, {}, {}, {}, it, conduct = br.app.stagebook.ui.setlists.ConductButtonUi(shown = true, armed = true)) }
            }
            br.app.stagebook.ui.band.ConductBar(br.app.stagebook.ui.band.ConductUi.Armed, {}, {}, {}, {})
        }
    })

    @Test @Config(qualifiers = PHONE)
    fun setlistJourney1cArmedPhone() = armed("jornada_setlist_1c_conduzir_armado")

    @Test fun setlistJourney1cArmedTablet() = armed("jornada_setlist_1c_conduzir_armado_tablet")

    @Test fun setlistJourney2Select() = journey("jornada_setlist_2_selecionar", { DrawerShot(HomeTab.SETLISTS) { SetlistsScreen(sets, {}, {}, {}, {}, it) } }) {
        compose.onNodeWithText("18/10/2026 20:30").performTouchInput { longClick() }
        compose.onNodeWithText(s("Casamento")).performClick()
    }

    @Test fun setlistJourney2bShare() = journey("jornada_setlist_2b_compartilhar_varios", {
        DrawerShot(HomeTab.SETLISTS) { SetlistsScreen(sets, {}, {}, {}, {}, it, online = true, band = 2, songsIn = { ids -> ids.size * 20 }) }
    }) {
        compose.onNodeWithText("18/10/2026 20:30").performTouchInput { longClick() }
        compose.onNodeWithText(s("Casamento")).performClick()
        compose.onNodeWithText(s("Show de sábado")).performClick()
        compose.onNodeWithContentDescription(str(R.string.share_title)).performClick()
    }

    @Test fun setlistJourney3Inside() = journey("jornada_setlist_3_dentro", { SetlistDetailScreen(set, null, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}) })

    @Test fun setlistJourney4SelectSongs() = journey("jornada_setlist_4_selecionar_musicas", { SetlistDetailScreen(set, null, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}) }) {
        compose.onNodeWithText("Wild Horses").performTouchInput { longClick() }
    }

    @Test fun setlistJourney5Add() = journey("jornada_setlist_5_adicionar", {
        br.app.stagebook.ui.setlists.PickSongsScreen(
            br.app.stagebook.ui.setlists.PickSongsUiState(
                setName = s("Show de sábado"),
                rows = songs.songs.filter { it.id != "1" && it.id != "4" }.map { br.app.stagebook.ui.setlists.PickRowUi(it.id, it.title, it.subtitle, inSet = false, selected = it.id == "2", songKey = it.songKey, bpm = it.bpm, capo = it.capo, hasTrack = it.hasTrack) },
                selectedCount = 1,
                tags = listOf(s("Internacional"), s("Nacional")),
                chosenTags = setOf(s("Nacional")),
            ),
            "", {}, {}, {}, {},
        )
    })

    // importer: the web page stays blank in the test (WebView without network); checks the top bar and the button
    @Test fun importTablet() = shoot("tablet_10_importar") { ImportScreen(ImportUiState(), "Hazard", {}, {}, {}) }

    @Test @Config(qualifiers = PHONE)
    fun importPhone() = shoot("celular_10_importar") { ImportScreen(ImportUiState(), "Hazard", {}, {}, {}) }

    // the song's MIDI (user, 07/11): a preset on entering, back on leaving
    // the window's content on its own: inside a Dialog the capture never got idle (the window is fine on the device)
    @Test
    fun editorMidiTablet() {
        val midi = br.app.stagebook.domain.SongMidi(
            enter = listOf(br.app.stagebook.domain.MidiMessage(br.app.stagebook.domain.MidiKind.CONTROL, channel = 2, number = 7, value = 100)),
        )
        shoot("tablet_4_editor_midi") {
            Box(Modifier.fillMaxSize().padding(Spacing.xl), contentAlignment = Alignment.Center) {
                Box(Modifier.width(560.dp)) { br.app.stagebook.ui.editor.MidiPanel(midi, {}, {}) }
            }
        }
    }

    // on a phone, bank and program one under the other with their whole labels, and the type wrapping (S26, 07/11)
    @Test @Config(qualifiers = PHONE)
    fun editorMidiPhone() {
        val midi = br.app.stagebook.domain.SongMidi(
            enter = listOf(br.app.stagebook.domain.MidiMessage(br.app.stagebook.domain.MidiKind.BANK_PROGRAM, channel = 1, bank = 2, number = 15)),
        )
        shoot("celular_4_editor_midi") {
            Box(Modifier.fillMaxSize().padding(Spacing.l), contentAlignment = Alignment.Center) { br.app.stagebook.ui.editor.MidiPanel(midi, {}, {}) }
        }
    }

    // Settings → Pedal: where the songs' MIDI goes
    @Test @Config(qualifiers = PHONE)
    fun settingsMidiOutPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage {
                        SettingsScreen(
                            settings.copy(look = settings.look.copy(midiOut = "2:WIDI Master", midiOutName = "WIDI Master"), midi = br.app.stagebook.data.MidiState(supported = true)),
                            SettingsActions(midiOutputs = listOf(br.app.stagebook.data.MidiOutput("2:WIDI Master", "WIDI Master", true))),
                            it, section = SettingsSection.BAND, onLeave = {}, onMenu = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("WIDI Master").performScrollTo()   // the whole card, down to the chosen device
        compose.onRoot().captureRoboImage("$SHOTS_DIR/celular_5_ajustes_midi_saida.png")
    }

    @Test fun settingsMidiOutTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage {
                        SettingsScreen(
                            settings.copy(look = settings.look.copy(midiOut = "2:WIDI Master", midiOutName = "WIDI Master"), midi = br.app.stagebook.data.MidiState(supported = true)),
                            SettingsActions(midiOutputs = listOf(br.app.stagebook.data.MidiOutput("2:WIDI Master", "WIDI Master", true))),
                            it, section = SettingsSection.BAND, onLeave = {}, onMenu = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("WIDI Master").performScrollTo()
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 150f) }   // the card's note too
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/tablet_5_ajustes_midi_saida.png")
    }

    // lyrics only profile: the editor shows no chords
    @Test @Config(qualifiers = PHONE)
    fun editorLyricsOnlyPhone() = shoot("celular_4_editor_so_letra") {
        SongEditorScreen(SongEditorUiState(false, EditorMode.EDIT, s("Canção de teste"), s("Banda Fictícia"), "", chordSong), {}, {}, {}, {}, {}, {}, {}, cursor = 0, look = Look(chords = false))
    }

    // the editor, two screens one at a time on every size (phone, tablet upright and lying down): Letra and Dados
    private val editorSong get() = SongEditorUiState(false, EditorMode.EDIT, s("Canção de teste"), s("Banda Fictícia"), "1999", chordSong, tags = listOf(s("Nacional"), "Rock"))

    // data: taps the Dados segment first. With the player on the backing track is a field too; the song has a capo, so the
    // note under key and capo shows
    private fun editorShot(name: String, data: Boolean) {
        compose.setContent {
            StagebookTheme {
                SongEditorScreen(
                    editorSong, {}, {}, {}, {}, {}, {}, {}, cursor = if (data) -1 else 0, look = Look(playerMode = true),
                    track = s("faixa.ogg"), trackName = s("Canção de teste (playback)"),
                    position = br.app.stagebook.ui.editor.EditorPosition(2, 12), midiOn = data,
                )
            }
        }
        if (data) compose.onNode(androidx.compose.ui.test.hasText(str(R.string.editor_tab_data)) and androidx.compose.ui.test.hasClickAction() and !androidx.compose.ui.test.hasSetTextAction()).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    // a song that is a PDF: the card takes the place of the lyrics field
    private fun editorPdf(name: String) {
        compose.setContent {
            StagebookTheme {
                SongEditorScreen(
                    editorSong, {}, {}, {}, {}, {}, {}, {}, cursor = 0, look = Look(playerMode = true),
                    pdf = br.app.stagebook.ui.editor.EditorPdf(s("Canção de teste - cifra.pdf"), pages = 3, bytes = 412_000, hidden = listOf(1)),
                    position = br.app.stagebook.ui.editor.EditorPosition(2, 12),
                )
            }
        }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test @Config(qualifiers = PHONE) fun editorPdfPhone() = editorPdf("celular_4_editor_pdf")
    @Test fun editorPdfTablet() = editorPdf("tablet_4_editor_pdf")

    @Test @Config(qualifiers = PHONE) fun editorLyricsPhone() = editorShot("celular_4_editor_letra", false)
    @Test fun editorLyricsTablet() = editorShot("tablet_4_editor_letra", false)
    @Test @Config(qualifiers = TABLET_PORTRAIT) fun editorLyricsTabletPortrait() = editorShot("tablet_em_pe_4_editor_letra", false)

    // an import over a song already in the library: the note says so, and Save asks before replacing its text
    private fun editorImportExisting(name: String) {
        compose.setContent {
            StagebookTheme {
                SongEditorScreen(editorSong.copy(mode = EditorMode.IMPORTED_UPDATE, unsaved = true), {}, {}, {}, {}, {}, {}, {}, cursor = 0, look = Look(playerMode = true))
            }
        }
        compose.onNodeWithContentDescription(str(R.string.action_save)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test @Config(qualifiers = PHONE) fun editorImportExistingPhone() = editorImportExisting("celular_4_editor_importar_existente")
    @Test fun editorImportExistingTablet() = editorImportExisting("tablet_4_editor_importar_existente")

    @Test @Config(qualifiers = PHONE) fun editorDataPhone() = editorShot("celular_4_editor_dados", true)
    @Test fun editorDataTablet() = editorShot("tablet_4_editor_dados", true)
    @Test @Config(qualifiers = TABLET_PORTRAIT) fun editorDataTabletPortrait() = editorShot("tablet_em_pe_4_editor_dados", true)

    /** Diagram of the chord tapped on stage (another window), on each instrument. */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun chordPopup(name: String, chord: String, instrument: br.app.stagebook.data.model.Instrument, extras: Boolean = true) {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
                br.app.stagebook.ui.stage.ChordShapePopup(chord, instrument, chordSong, {}, {}, extras = extras)
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    // T15: the scroll icon on the clock line opens the small window with play and speed
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun autoScrollDialog() = autoScrollDialogShot("tablet_6_palco_rolagem_auto")

    @Test @Config(qualifiers = PHONE)
    fun autoScrollDialogPhone() = autoScrollDialogShot("celular_7_palco_rolagem_auto")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun autoScrollDialogShot(name: String) {
        compose.setContent {
            StagebookTheme { StageScreen(stage.copy(look = stage.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
        }
        compose.onNodeWithContentDescription(str(R.string.stage_auto_title)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    // scrolling: the icon next to the clock becomes pause
    @Test fun autoScrollRunning() {
        compose.setContent {
            StagebookTheme { StageScreen(stage.copy(look = stage.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
        }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(str(R.string.stage_auto_title)).performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.onNodeWithContentDescription(str(R.string.stage_auto_play)).performClick()
        repeat(90) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.onRoot().captureRoboImage("$SHOTS_DIR/tablet_6_palco_rolando.png")
    }

    // T25: backup in Settings → Library and the choice of parts (all checked)
    @Test fun settingsLibraryBackup() = shootLyricsAt("tablet_5_ajustes_backup", settings, str(R.string.backup_open_card), section = SettingsSection.LIBRARY)

    @Test @Config(qualifiers = PHONE)
    fun settingsLibraryBackupPhone() = shootLyricsAt("celular_5_ajustes_backup", settings, str(R.string.backup_open_card), section = SettingsSection.LIBRARY)

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun backupPartsDialog() {
        compose.setContent {
            StagebookTheme {
                br.app.stagebook.ui.settings.BackupPartsDialog(s("Abrir arquivo"), s("Abrir"), br.app.stagebook.data.Backup.Part.entries.toSet(), { _, _ -> }, {}, warning = s("Os ajustes do arquivo substituem os daqui."))
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_5_backup_restaurar.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun backupPartsDialogPhone() {
        compose.setContent {
            StagebookTheme {
                br.app.stagebook.ui.settings.BackupPartsDialog(s("Abrir arquivo"), s("Abrir"), br.app.stagebook.data.Backup.Part.entries.toSet(), { _, _ -> }, {}, warning = s("Os ajustes do arquivo substituem os daqui."))
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/celular_5_backup_restaurar.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun factoryResetDialog() {
        compose.setContent { StagebookTheme { br.app.stagebook.ui.settings.FactoryResetDialog({}, {}, {}, code = "4827") } }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_5_apagar_tudo.png")
    }

    // no phone capture: a text field inside a dialog never settles in Robolectric (even a bare BasicTextField in a
    // Dialog, at any size; probed 22/11, with the clock running or still). The tablet one passes only because
    // captureScreenRoboImage doesn't wait. The phone picture is a device photo (tools/device-shots)

    // T33c: the metronome next to the clock and its small window
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun metronomeDialog() = metronomeDialogShot("tablet_6_palco_metronomo")

    @Test @Config(qualifiers = PHONE)
    fun metronomeDialogPhone() = metronomeDialogShot("celular_7_palco_metronomo")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun metronomeDialogShot(name: String) {
        compose.setContent { StagebookTheme { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) } }
        compose.onNodeWithContentDescription(str(R.string.metro_title)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    // the clock's show counter (user, 07/11): time left near the end, and the show's length window
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun showCounter() = showCounterShot("tablet_6_palco_tempo_show")

    @Test @Config(qualifiers = PHONE)
    fun showCounterPhone() = showCounterShot("celular_7_palco_tempo_show")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun showCounterShot(name: String) {
        val start = System.currentTimeMillis() - (60 - 7) * 60_000L
        val counting = stage.copy(look = stage.look.copy(clockMode = br.app.stagebook.data.model.StageClockMode.LEFT, showStart = start))
        compose.setContent { StagebookTheme { StageScreen(counting, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) } }
        compose.onNode(androidx.compose.ui.test.hasContentDescription(str(R.string.stage_clock_left), substring = true))
            .performTouchInput { longClick() }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun metronomeCount() = metronomeCountShot("tablet_6_palco_metronomo_contagem")

    @Test @Config(qualifiers = PHONE)
    fun metronomeCountPhone() = metronomeCountShot("celular_7_palco_metronomo_contagem")

    private fun metronomeCountShot(name: String) {
        compose.setContent { StagebookTheme { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) } }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(str(R.string.metro_title)).performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.onNodeWithContentDescription(str(R.string.metro_play)).performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    // the metronome is at the end of Stage look: a tall capture so it shows (it used to be its own section)
    @Test @Config(qualifiers = TABLET_TALL)
    fun settingsMetronomeTablet() = shoot("tablet_5_ajustes_metronomo") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(fontSp = 30f)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    @Test @Config(qualifiers = "pt-rBR-w412dp-h1150dp-port-xxhdpi")
    fun settingsMetronomePhone() = shoot("celular_5_ajustes_metronomo") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(fontSp = 30f)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    // T20: with a capo, the window explains the shape and has Play
    @Test fun chordPopupCapo() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
                br.app.stagebook.ui.stage.ChordShapePopup("G", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, chordSong, {}, {})
            }
        }
        @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_6_acorde_tocar.png")
    }

    // a diagram starting above the 1st fret: the fret number on the left (A with a barre on the 5th)
    @Test fun chordDiagramHighFret() = shoot("acorde_casa_5") {
        androidx.compose.foundation.layout.Box(Modifier.padding(32.dp)) {
            br.app.stagebook.ui.components.ChordDiagram(
                "A", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR,
                br.app.stagebook.domain.Voicings.Shape(listOf(5, 7, 7, 6, 5, 5)), null, MaterialTheme.colorScheme.onSurface,
                width = 240.dp,
            )
        }
    }

    // F# with the barre on the 2nd fret (how the barre is drawn; user's request, 30/10)
    @Test fun chordDiagramBarre() = shoot("acorde_fsustenido_pestana") {
        androidx.compose.foundation.layout.Box(Modifier.padding(32.dp)) {
            br.app.stagebook.ui.components.ChordDiagram(
                "F#", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR,
                br.app.stagebook.domain.Voicings.Shape(listOf(2, 4, 4, 3, 2, 2)), null, MaterialTheme.colorScheme.onSurface,
                width = 240.dp,
            )
        }
    }

    // keyboard with a capo chart: chords in the sounding key, the notice at the top and the first-time message
    @Test fun stageKeyboardCapo() = shoot("tablet_6_palco_teclado_capo") { StageKeyboardCapo() }

    @Test @Config(qualifiers = PHONE)
    fun stageKeyboardCapoPhone() = shoot("celular_7_palco_teclado_capo") { StageKeyboardCapo() }

    @Composable
    private fun StageKeyboardCapo() =
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false)), look = stage.look.copy(instrument = br.app.stagebook.data.model.Instrument.KEYBOARD)), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})

    // T21: the chord's second screen (harmonic field)
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun chordDetails() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
                br.app.stagebook.ui.stage.ChordShapePopup("C", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, chordSong, {}, {})
            }
        }
        compose.onNodeWithText(str(R.string.chord_details)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_6_acorde_detalhes.png")
    }

    // with a capo the diagram shows it: the bar, its fret, and the shape played from there
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun chordCapo() = chordCapoShot("tablet_6_acorde_capo")

    @Test @Config(qualifiers = PHONE)
    fun chordCapoPhone() = chordCapoShot("celular_6_acorde_capo")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun chordCapoShot(name: String) {
        val capoSong = s("{key: Em}\n{capo: 2}\n[Em7]Linha de [G]teste")
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), capoSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
                br.app.stagebook.ui.stage.ChordShapePopup("Em7", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, capoSong, {}, {})
            }
        }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    // on a phone, with a capo: the field shows what sounds (F#m7 in F#m) and long chords wrap to a second row
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun chordDetailsCapoPhone() {
        val capoSong = s("{key: Em}\n{capo: 2}\n[Em7]Linha de [G]teste\n[D4]Outra [A7(4)]linha")
        compose.setContent {
            StagebookTheme {
                br.app.stagebook.ui.stage.ChordShapePopup("Em7", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, capoSong, {}, {})
            }
        }
        compose.onNodeWithText(str(R.string.chord_details)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/celular_6_acorde_detalhes.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun chordDetailsSeventh() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
                br.app.stagebook.ui.stage.ChordShapePopup("D7", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, chordSong, {}, {})
            }
        }
        compose.onNodeWithText(str(R.string.chord_details)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_6_acorde_detalhes_7.png")
    }

    // Settings → Advanced (31/10): Android settings, all on except debugging; tall so the three cards show whole
    @Test @Config(qualifiers = TABLET_TALL)
    fun settingsAdvancedTablet() = shoot("tablet_5_ajustes_avancado") {
        SettingsPage {
            SettingsScreen(settings, SettingsActions(advanced = br.app.stagebook.ui.settings.sampleAdvanced), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE)
        }
    }

    @Test @Config(qualifiers = "pt-rBR-w412dp-h1150dp-port-xxhdpi")
    fun settingsAdvancedPhone() = shoot("celular_5_ajustes_avancado") {
        SettingsPage {
            SettingsScreen(settings, SettingsActions(advanced = br.app.stagebook.ui.settings.sampleAdvanced), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE)
        }
    }

    // without the permission: the card with the command to give it from the computer
    @Test @Config(qualifiers = PHONE)
    fun settingsAdvancedNoPermissionPhone() = shootAdvancedNoPermission("celular_5_ajustes_avancado_permissao")

    @Test fun settingsAdvancedNoPermissionTablet() = shootAdvancedNoPermission("tablet_5_ajustes_avancado_permissao")

    private fun shootAdvancedNoPermission(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage {
                        SettingsScreen(settings, SettingsActions(advanced = br.app.stagebook.ui.settings.sampleAdvanced.copy(canWrite = false)), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE)
                    }
                }
            }
        }
        compose.onNodeWithText(str(R.string.advanced_permission_copy)).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun settingsEssentialTablet() = shoot("tablet_5_ajustes_essencial") {
        val look = settings.look.copy(bandOn = false, internetOn = false, extrasOn = false, playerMode = false)
        SettingsPage { SettingsScreen(settings.copy(look = look), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE) }
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsEssentialPhone() = shoot("celular_5_ajustes_essencial") {
        val look = settings.look.copy(bandOn = false, internetOn = false, extrasOn = false, playerMode = false)
        SettingsPage { SettingsScreen(settings.copy(look = look), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE) }
    }

    // T03: the app in English (the base), to check the translation
    @Test @Config(qualifiers = "en-w1280dp-h800dp-land-hdpi")
    fun englishSongsTablet() = shoot("ingles_1_musicas") { DrawerShot(HomeTab.SONGS) { Songs(it) } }

    @Test @Config(qualifiers = "en-w1280dp-h800dp-land-hdpi")
    fun englishSettingsTablet() = shoot("ingles_2_ajustes_essencial") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE) }
    }

    @Test fun essentialAlertTablet() = shoot("tablet_1_aviso_essencial") {
        DrawerShot(HomeTab.SONGS) { Songs(it) }
        br.app.stagebook.ui.home.EssentialAlert(Look(bandOn = false, internetOn = false, playerMode = false, extrasOn = false), {}, {})
    }

    @Test @Config(qualifiers = PHONE)
    fun essentialAlertPhone() = shoot("celular_1_aviso_essencial") {
        DrawerShot(HomeTab.SONGS) { Songs(it) }
        br.app.stagebook.ui.home.EssentialAlert(Look(bandOn = false, internetOn = false, playerMode = false, extrasOn = false), {}, {})
    }

    @Test fun someOffAlertTablet() = shoot("tablet_1_aviso_desligadas") {
        DrawerShot(HomeTab.SONGS) { Songs(it) }
        br.app.stagebook.ui.home.EssentialAlert(Look(bandOn = false, extrasOn = false), {}, {})
    }

    @Test fun essentialBannerTablet() = shoot("tablet_1_musicas_essencial") {
        // the leaf next to the title instead of a strip (user, 01/11)
        androidx.compose.runtime.CompositionLocalProvider(br.app.stagebook.ui.components.LocalHomeStatus provides br.app.stagebook.ui.components.HomeStatus(true, 0, {}, {})) {
            DrawerShot(HomeTab.SONGS) { Songs(it) }
        }
    }

    @Test fun settingsScreenTablet() = shoot("tablet_5_ajustes_banda_transmissao") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.BAND) }
    }

    // T11: the same setlist sent by two members stays together in the inbox
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun inboxVersions() {
        val now = System.currentTimeMillis()
        val items = listOf(
            br.app.stagebook.data.BandInbox.Item("1", "a", s("Celular da Ana"), s("STAGEBOOK1\n12\nShow de sábado"), at = now - 600_000),
            br.app.stagebook.data.BandInbox.Item("2", "b", s("Tablet do Beto"), s("STAGEBOOK1\n12\nShow de sábado"), at = now - 60_000),
            br.app.stagebook.data.BandInbox.Item("3", "c", s("Celular do Caio"), s("STAGEBOOK1\n8\nEnsaio"), at = now - 300_000, updated = true),
        )
        compose.setContent { StagebookTheme { br.app.stagebook.ui.share.InboxDialog(items, {}, {}, {}) } }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_2_recebidos_versoes.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun inboxVersionsPhone() {
        val now = System.currentTimeMillis()
        val items = listOf(
            br.app.stagebook.data.BandInbox.Item("1", "a", s("Celular da Ana"), s("STAGEBOOK1\n12\nShow de sábado"), at = now - 600_000),
            br.app.stagebook.data.BandInbox.Item("2", "b", s("Tablet do Beto"), s("STAGEBOOK1\n12\nShow de sábado"), at = now - 60_000),
            br.app.stagebook.data.BandInbox.Item("3", "c", s("Celular do Caio"), s("STAGEBOOK1\n8\nEnsaio"), at = now - 300_000, updated = true),
        )
        compose.setContent { StagebookTheme { br.app.stagebook.ui.share.InboxDialog(items, {}, {}, {}) } }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/celular_2_recebidos_versoes.png")
    }

    @Test fun chordPopupGuitar() = chordPopup("tablet_6_acorde_violao", "F", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR)
    @Test @Config(qualifiers = PHONE)
    fun chordPopupGuitarPhone() = chordPopup("celular_6_acorde_violao", "F", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR)
    // essential mode: no sound and no Details, the diagram and its shapes stay (user, 01/11)
    @Test fun chordPopupEssential() = chordPopup("tablet_6_acorde_essencial", "F", br.app.stagebook.data.model.Instrument.ACOUSTIC_GUITAR, extras = false)
    @Test fun chordPopupUkulele() = chordPopup("tablet_6_acorde_ukulele", "G", br.app.stagebook.data.model.Instrument.UKULELE)
    @Test fun chordPopupKeyboard() = chordPopup("tablet_6_acorde_teclado", "Am7", br.app.stagebook.data.model.Instrument.KEYBOARD)
    @Test fun chordPopupCavaquinho() = chordPopup("tablet_6_acorde_cavaquinho", "D", br.app.stagebook.data.model.Instrument.CAVAQUINHO)
    @Test fun chordPopupElectricGuitar() = chordPopup("tablet_6_acorde_guitarra", "A", br.app.stagebook.data.model.Instrument.ELECTRIC_GUITAR)

    private val notes = listOf(
        br.app.stagebook.data.VersionNotes(
            1210, "0.1.1210",
            en = listOf("The capo shows on the chord diagram, in a fret of its own.", "Saving a song opens it on stage."),
            pt = listOf("O capo aparece no desenho do acorde, numa casa própria.", "Salvar uma música agora abre ela no palco."),
        ),
    )
    private val skippedNotes = notes + br.app.stagebook.data.VersionNotes(
        729, "0.1.729",
        en = listOf("Deleting the song open on stage goes back to the previous screen."),
        pt = listOf("Excluir a música aberta no palco volta para a tela anterior."),
    )

    // what's new, on a phone: one version, and someone who skipped versions
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun updateOfferPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { Songs(it) } }
                br.app.stagebook.ui.AppUpdateDialog(br.app.stagebook.data.UpdateOffer.Available("0.1.1210 (abc1234)", skippedNotes), {}, {}, {}, {})
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/celular_8_versao_nova.png")
    }

    /** New app version offered on open (another window). */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun updateOfferTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { Songs(it) } }
                br.app.stagebook.ui.AppUpdateDialog(br.app.stagebook.data.UpdateOffer.Available("0.1.1210 (abc1234)", notes), {}, {}, {}, {})
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_8_versao_nova.png")
    }

    /** Downloaded on a Samsung: Auto Blocker may stop the install. */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun updateReadyAutoBlockerTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { Songs(it) } }
                br.app.stagebook.ui.AppUpdateDialog(br.app.stagebook.data.UpdateOffer.Ready(java.io.File("update.apk")), {}, {}, {}, {}, onAutoBlocker = {})
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/tablet_8_bloqueador.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun updateReadyAutoBlockerPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { Songs(it) } }
                br.app.stagebook.ui.AppUpdateDialog(br.app.stagebook.data.UpdateOffer.Ready(java.io.File("update.apk")), {}, {}, {}, {}, onAutoBlocker = {})
            }
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/celular_8_bloqueador.png")
    }

    // adding songs to a setlist, inside the menu as in the app: the one the setlist already has, two checked with the number
    // of the place each will take, and the total on the check at the top
    @Composable
    private fun PickSongs() = DrawerShot(HomeTab.SETLISTS) {
        br.app.stagebook.ui.setlists.PickSongsScreen(
            br.app.stagebook.ui.setlists.PickSongsUiState(
                setName = s("Show de sábado"),
                rows = songs.songs.map {
                    br.app.stagebook.ui.setlists.PickRowUi(
                        it.id, it.title, it.subtitle, inSet = it.id == "1", selected = it.id == "1" || it.id == "2" || it.id == "3",
                        songKey = it.songKey, bpm = it.bpm, capo = it.capo, hasTrack = it.hasTrack, order = when (it.id) { "1" -> 1; "2" -> 2; "3" -> 3; else -> 0 },
                    )
                },
                selectedCount = 2,
                inSetCount = 1,
                tags = listOf(s("Internacional"), s("Nacional")),
            ),
            "", {}, {}, {}, {}, it,
        )
    }

    @Test fun pickSongsTablet() = shoot("tablet_9_escolher_musicas") { PickSongs() }

    @Test @Config(qualifiers = PHONE)
    fun pickSongsPhone() = shoot("celular_9_escolher_musicas") { PickSongs() }

    // Settings in the side menu: only the groups and the search; each group opens on its own page (user, 19/11)
    @Test fun settingsTablet() = shoot("tablet_5_ajustes") {
        DrawerShot(HomeTab.SETTINGS) { br.app.stagebook.ui.settings.SettingsMenu(settings, { _, _ -> }, it) }
    }

    // the strip in context: below a follower's stage, with the current song missing for the bass player. T28: bigger
    // section titles, with a light background, and the size adjustable in Settings → Lyrics sections
    // the tablet opens Lyrics by default, so without scrolling this was the same picture as tablet_5_ajustes: scroll the
    // Section titles card into view, down to its last switch
    @Test fun settingsSectionsTablet() = shootLyricsAt("tablet_5_ajustes_secoes", settings, str(R.string.settings_translate_sections), extraUp = 50f)

    @Test fun conductOnStage() = shoot("tablet_6_palco_acompanhando") { ConductOnStage() }

    @Test @Config(qualifiers = PHONE)
    fun conductOnStagePhone() = shoot("celular_7_palco_acompanhando") { ConductOnStage() }

    @Composable
    private fun ConductOnStage() {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
            br.app.stagebook.ui.band.ConductBar(
                br.app.stagebook.ui.band.ConductUi.Following(s("Voz"), s("Garota de Ipanema"), false, false, listOf(s("Baixo")), emptyList()),
                {}, {}, {}, {},
            )
        }
    }

    @Test fun conductBar() = shoot("banda_conduzir_faixas") { br.app.stagebook.ui.band.ConductBarSamplesForTest() }

    @Test @Config(qualifiers = PHONE)
    fun conductBarPhone() = shoot("banda_conduzir_faixas_celular") { br.app.stagebook.ui.band.ConductBarSamplesForTest() }

    // the leader's "What's missing", with what it sends
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun conductLacks() {
        compose.setContent { StagebookTheme { br.app.stagebook.ui.band.LacksDialog(br.app.stagebook.ui.band.sampleLackers, false, {}, {}) } }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/banda_conduzir_falta.png")
    }

    // a follower's "See what's missing here": the copy to ask for and the three ways to get the songs
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun followerLacks(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
                        br.app.stagebook.ui.band.ConductBar(
                            br.app.stagebook.ui.band.ConductUi.Following(s("Voz"), s("Garota de Ipanema"), false, false, emptyList(), listOf("Wave", "Corcovado")),
                            {}, {}, {}, {}, options = br.app.stagebook.ui.band.AskOptions(bandDevices = 2, internetFrom = s("Voz")),
                        )
                    }
                }
            }
        }
        compose.onNodeWithText(str(R.string.conduct_see_lacks_here)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    /** The strip saying what has just happened, over the stage: the whole sentence, and nothing of the stage under it. */
    private fun followerNotice(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
                        br.app.stagebook.ui.band.ConductBar(
                            br.app.stagebook.ui.band.ConductUi.Following(s("Voz"), s("Garota de Ipanema"), false, false, emptyList(), listOf("Wave", "Corcovado")),
                            {}, {}, {}, {}, notice = str(R.string.scan_internet_sent, s("Voz")),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun followerNoticeTablet() = followerNotice("banda_seguir_aviso")

    @Test @Config(qualifiers = PHONE)
    fun followerNoticePhone() = followerNotice("banda_seguir_aviso_celular")

    @Test fun followerLacksTablet() = followerLacks("banda_seguir_falta")

    @Test @Config(qualifiers = PHONE)
    fun followerLacksPhone() = followerLacks("banda_seguir_falta_celular")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun conductLacksPhone() {
        compose.setContent { StagebookTheme { br.app.stagebook.ui.band.LacksDialog(br.app.stagebook.ui.band.sampleLackers, false, {}, {}) } }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/banda_conduzir_falta_celular.png")
    }

    @Test fun settingsUpdateTablet() = shoot("tablet_5_ajustes_atualizar") {
        SettingsPage {
            SettingsScreen(
                settings.copy(update = br.app.stagebook.ui.settings.UpdateState.Available("0.1.1210 (abc1234)", notes)),
                SettingsActions(),
                it,
                section = br.app.stagebook.ui.settings.SettingsSection.ABOUT, onLeave = {}, onMenu = {},
            )
        }
    }

    private val settings = SettingsUiState(
        false, Look(pedalName = "PageFlip Firefly", pedalKeys = mapOf(android.view.KeyEvent.KEYCODE_PAGE_UP to PedalAction.PREVIOUS_SONG, br.app.stagebook.domain.MidiCode.of(0xB0, 64) to PedalAction.NEXT)), 42, 3, PedalKeyUi("PAGE_DOWN", PedalAction.NEXT, "PageFlip Firefly", android.view.KeyEvent.KEYCODE_PAGE_DOWN), "0.1.1200", pedalConnected = true,
        playedSongs = 128, playedDays = 14,   // the history of what was played (user, 22/11)
        missingData = 7,   // songs lacking artist, year, BPM or length (user, 22/11)
    )

    // the report of what was played (user, 23/11): the period's songs day by day, and the spreadsheet from there
    private val playedLines = listOf(
        br.app.stagebook.data.model.PlayEntry("2026-11-07", "Hazard", "Richard Marx", s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-07", s("Malandragem"), s("Cássia Eller"), s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-07", "Wild Horses", "The Rolling Stones", s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-14", s("Tempo Perdido"), s("Legião Urbana"), s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-14", "Hazard", "Richard Marx", s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-14", s("Por Enquanto"), s("Legião Urbana"), s("Show de sábado")),
        br.app.stagebook.data.model.PlayEntry("2026-11-21", s("Malandragem"), s("Cássia Eller")),
        br.app.stagebook.data.model.PlayEntry("2026-11-21", "Wild Horses", "The Rolling Stones"),
    )

    @Composable
    private fun PlayReport(view: br.app.stagebook.domain.PlayHistory.View = br.app.stagebook.domain.PlayHistory.View.DAYS) = br.app.stagebook.ui.settings.PlayReportScreen(
        playedLines, br.app.stagebook.domain.PlayHistory.Period.MONTH, {}, { _, _ -> }, {}, today = java.time.LocalDate.parse("2026-11-23"), view = view,
    )

    @Test @Config(qualifiers = PHONE)
    fun settingsPhonePlayed() = shoot("celular_5_ajustes_tocadas") { PlayReport() }

    @Test fun settingsTabletPlayed() = shoot("tablet_5_ajustes_tocadas") { PlayReport() }

    // by song: each one once with how many times (user, 23/11)
    @Test @Config(qualifiers = PHONE)
    fun settingsPhonePlayedBySong() = shoot("celular_5_ajustes_tocadas_musica") { PlayReport(br.app.stagebook.domain.PlayHistory.View.SONGS) }

    @Test fun settingsTabletPlayedBySong() = shoot("tablet_5_ajustes_tocadas_musica") { PlayReport(br.app.stagebook.domain.PlayHistory.View.SONGS) }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneList() = shoot("celular_5_ajustes") { DrawerShot(HomeTab.SETTINGS) { br.app.stagebook.ui.settings.SettingsMenu(settings, { _, _ -> }, it) } }

    // Turn the page (user, 14/11): the mode, then the pedal and MIDI card (the MIDI output and the show are below)
    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneTurnPage() = shoot("celular_5_ajustes_virar") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    @Test fun settingsTabletTurnPage() = shoot("tablet_5_ajustes_virar") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneAbout() = shoot("celular_5_ajustes_sobre") {
        SettingsPage {
            SettingsScreen(
                settings.copy(update = br.app.stagebook.ui.settings.UpdateState.Available("0.1.1210 (abc1234)", notes)),
                SettingsActions(), it, section = SettingsSection.ABOUT, onLeave = {}, onMenu = {},
            )
        }
    }

    // the search (user, 14/11): "midi" over the list of groups, with the path of each result
    private fun shootSearch(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    DrawerShot(HomeTab.SETTINGS) {
                        // the extras off: the songs' MIDI output is not on screen, and the search still finds it, dimmed, with the reason
                        br.app.stagebook.ui.settings.SettingsMenu(settings.copy(look = settings.look.copy(extrasOn = false), midi = br.app.stagebook.data.MidiState(supported = true)), { _, _ -> }, it)
                    }
                }
            }
        }
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput(str(R.string.kw_midi).substringBefore(' '))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneSearch() = shootSearch("celular_5_ajustes_busca")

    @Test fun settingsTabletSearch() = shootSearch("tablet_5_ajustes_busca")

    // T37: editor on the computer on, with the address and one authorized computer
    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneWebEditor() = shoot("celular_5_ajustes_editor_web") {
        SettingsPage {
            SettingsScreen(
                settings.copy(look = settings.look.copy(webEditorOn = true)),
                SettingsActions(web = br.app.stagebook.ui.web.WebEditorUi("http://192.168.0.10:8090", listOf(br.app.stagebook.ui.web.WebDeviceUi("1", "Chrome · Windows")))),
                it, section = SettingsSection.BAND, onLeave = {}, onMenu = {},
            )
        }
    }

    @Test fun settingsTabletWebEditor() = shoot("tablet_5_ajustes_editor_web") {
        SettingsPage {
            SettingsScreen(
                settings.copy(look = settings.look.copy(webEditorOn = true)),
                SettingsActions(web = br.app.stagebook.ui.web.WebEditorUi("http://192.168.0.10:8090", listOf(br.app.stagebook.ui.web.WebDeviceUi("1", "Chrome · Windows")))),
                it, section = SettingsSection.BAND, onLeave = {}, onMenu = {},
            )
        }
    }

    // L13: what a TV or projector shows, the part the stage has in view (1080p, on its side)
    @Test @Config(qualifiers = "pt-rBR-w960dp-h540dp-land-xhdpi")
    fun externalScreen() = shoot("tela_externa") {
        br.app.stagebook.ui.stage.ExternalStageContent(
            // the first verse, as the stage's first page holds it
            br.app.stagebook.ui.stage.MirrorFrame("c", s("Canção de teste"), s("Banda Fictícia"), chordSong, lines = 5..9),
            stage.look, { java.io.File(it) },
        )
    }

    @Test @Config(qualifiers = "pt-rBR-w412dp-h1240dp-port-xxhdpi")   // tall enough for both pedals' buttons
    fun settingsPhonePedal() = shoot("celular_5_ajustes_pedal") {
        SettingsPage { SettingsScreen(twoPedals, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    // the Buttons card whole, down to the second pedal's buttons (a tall tablet left half the picture empty)
    @Test fun settingsTabletPedal() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(twoPedals, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
                }
            }
        }
        compose.onNodeWithText(str(R.string.settings_pedal_group_off, "CubeTurner")).performScrollTo()
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 250f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/tablet_5_ajustes_pedal.png")
    }

    // two pedals: the MIDI one connected (its two buttons on the same CC, 127 and 0) on top, the regular one off and
    // faded below (user, 01/11: the old pedal's buttons mixed into the list)
    private val twoPedals: SettingsUiState get() {
        val cc = br.app.stagebook.domain.MidiCode.of(0xB0, 27)
        val up = br.app.stagebook.domain.MidiCode.withValue(cc, 127)
        val down = br.app.stagebook.domain.MidiCode.withValue(cc, 0)
        val left = android.view.KeyEvent.KEYCODE_DPAD_LEFT
        val right = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        return settings.copy(
            look = settings.look.copy(
                pedalName = "CubeTurner", midiBtAddress = "AA:BB", midiBtName = "Hotone Control",
                pedalSeen = listOf(left, right, up, down), pedalKeys = mapOf(up to PedalAction.NEXT_SONG, down to PedalAction.PREVIOUS_SONG),
            ),
            lastKey = PedalKeyUi("", PedalAction.PREVIOUS_SONG, "Hotone Control", down),
            pedalConnected = false,
            midi = br.app.stagebook.data.MidiState(connected = listOf(br.app.stagebook.data.MidiDeviceUi("Hotone Control", bluetooth = true))),
        )
    }

    // the grouping itself: connected pedal first, each pedal under its own name
    @Test @Config(qualifiers = "pt-rBR-w412dp-h2200dp-port-xxhdpi")
    fun pedalButtonsGroupedByPedal() {
        compose.setContent { StagebookTheme { SettingsScreen(twoPedals, SettingsActions(), section = SettingsSection.PAGE, onLeave = {}, onMenu = {}) } }
        val on = compose.onNodeWithText(str(R.string.settings_pedal_group_on, "Hotone Control")).fetchSemanticsNode().boundsInRoot.top
        val off = compose.onNodeWithText(str(R.string.settings_pedal_group_off, "CubeTurner")).fetchSemanticsNode().boundsInRoot.top
        assertTrue("conectado em cima: $on < $off", on < off)
    }

    // a USB MIDI pedal (no hardware to test with, user 01/11): same reading as Bluetooth; its group carries its name
    // when plugged in and "MIDI USB" when not, never "Bluetooth"
    @Test @Config(qualifiers = "pt-rBR-w412dp-h2200dp-port-xxhdpi")
    fun usbMidiPedalGroupName() {
        val code = br.app.stagebook.domain.MidiCode.withValue(br.app.stagebook.domain.MidiCode.of(0xB0, 27), 0)
        val usb = br.app.stagebook.data.MidiState(connected = listOf(br.app.stagebook.data.MidiDeviceUi("FS-1 USB MIDI", bluetooth = false)))
        var state by mutableStateOf(settings.copy(look = Look(pedalName = "CubeTurner", pedalSeen = listOf(android.view.KeyEvent.KEYCODE_DPAD_LEFT, code)), midi = usb, pedalConnected = false))
        compose.setContent { StagebookTheme { SettingsScreen(state, SettingsActions(), section = SettingsSection.PAGE, onLeave = {}, onMenu = {}) } }
        compose.onNodeWithText(str(R.string.settings_pedal_group_on, "FS-1 USB MIDI")).assertExists()
        state = state.copy(midi = br.app.stagebook.data.MidiState())
        compose.waitForIdle()
        compose.onNodeWithText(str(R.string.settings_pedal_group_off, str(R.string.settings_pedal_kind_midi_usb))).assertExists()
    }

    // pedal with the button that plays/pauses the backing track (player mode on)
    @Test @Config(qualifiers = "pt-rBR-w412dp-h2200dp-port-xxhdpi")
    fun settingsPhonePedalPlay() = shoot("jornada_pedal_play_pause") {
        val st = settings.copy(
            look = settings.look.copy(playerMode = true, pedalKeys = settings.look.pedalKeys + (android.view.KeyEvent.KEYCODE_B to PedalAction.PLAY_PAUSE)),
            lastKey = PedalKeyUi("B", PedalAction.PLAY_PAUSE, "PageFlip Firefly", android.view.KeyEvent.KEYCODE_B),
        )
        SettingsPage { SettingsScreen(st, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneChords() = shoot("celular_5_ajustes_cifras") { SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.CHORDS) } }

    // the tablet shows more of Lyrics at once: scroll the Chords in the lyrics card into view, down to its color
    @Test fun settingsTabletChords() = shoot("tablet_5_ajustes_cifras") { SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.CHORDS) } }

    // the whole Settings → Chords screen (tall, no scrolling): instrument, diagram on tap and chord list
    @Test @Config(qualifiers = "pt-rBR-w412dp-h2200dp-port-xxhdpi")
    fun settingsPhoneChordsFull() = shoot("celular_5_ajustes_cifras_inteira") {
        SettingsPage {
            SettingsScreen(settings.copy(look = settings.look.copy(chordList = br.app.stagebook.data.model.ChordListPlace.TOP)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.CHORDS)
        }
    }

    @Test @Config(qualifiers = TABLET_TALL)
    // the tablet's Lyrics is longer than even the tall screen: scroll the Chord diagrams card into view, whole
    fun settingsTabletChordsFull() {
        val st = settings.copy(look = settings.look.copy(chordList = br.app.stagebook.data.model.ChordListPlace.TOP))
        shootLyricsAt("tablet_5_ajustes_cifras_inteira", st, str(R.string.settings_chord_list), extraUp = 700f, section = SettingsSection.CHORDS)
    }

    // black chord on a black background: the hard-to-read warning shows
    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneChordsIllegible() = shoot("celular_5_ajustes_cifras_ilegivel") {
        val dark = settings.copy(look = settings.look.copy(chordColor = 0xFF000000.toInt()))
        SettingsPage { SettingsScreen(dark, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LYRICS) }
    }

    // the warning sits below the fold on the tablet: scroll to it
    @Test fun settingsTabletChordsIllegible() {
        val dark = settings.copy(look = settings.look.copy(chordColor = 0xFF000000.toInt()))
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(dark, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LYRICS) }
                }
            }
        }
        // the first warning (under the background color), as on the phone; the chord and title cards repeat it
        compose.onAllNodesWithText(str(R.string.settings_illegible_chords))[0].performScrollTo()
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 100f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/tablet_5_ajustes_cifras_ilegivel.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneLanguage() = shoot("celular_5_ajustes_lingua") {
        SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.DEVICE) }
    }

    // MIDI pedal: a USB one plugged in and a saved Bluetooth one out of range; button test with a MIDI message
    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneMidi() = shoot("celular_5_ajustes_pedal_midi") {
        val code = br.app.stagebook.domain.MidiCode.of(0xB0, 64)
        val midi = settings.copy(
            look = settings.look.copy(midiBtAddress = "AA:BB", midiBtName = "AirTurn BT200"),
            lastKey = PedalKeyUi("", PedalAction.NEXT, "FS-1 USB MIDI", code),
            midi = br.app.stagebook.data.MidiState(
                connected = listOf(br.app.stagebook.data.MidiDeviceUi("FS-1 USB MIDI", bluetooth = false)),
                searched = true,
                found = listOf(br.app.stagebook.data.MidiFound("AirTurn BT200", "AA:BB")),
            ),
        )
        SettingsPage { SettingsScreen(midi, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    @Test fun settingsTabletMidi() = shoot("tablet_5_ajustes_pedal_midi") {
        val code = br.app.stagebook.domain.MidiCode.of(0xB0, 64)
        val midi = settings.copy(
            look = settings.look.copy(midiBtAddress = "AA:BB", midiBtName = "AirTurn BT200"),
            lastKey = PedalKeyUi("", PedalAction.NEXT, "FS-1 USB MIDI", code),
            midi = br.app.stagebook.data.MidiState(
                connected = listOf(br.app.stagebook.data.MidiDeviceUi("FS-1 USB MIDI", bluetooth = false)),
                searched = true,
                found = listOf(br.app.stagebook.data.MidiFound("AirTurn BT200", "AA:BB")),
            ),
        )
        SettingsPage { SettingsScreen(midi, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneLyrics() = shoot("celular_5_ajustes_letra") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(fontSp = 72f)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LYRICS) }
    }

    @Test fun settingsTabletLyrics() = shoot("tablet_5_ajustes_letra") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(fontSp = 72f)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LYRICS) }
    }

    // the stage preview stays pinned while scrolling to the section titles (user, 01/11)
    @Test @Config(qualifiers = PHONE)
    fun settingsPhoneLyricsScrolled() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(fontSp = 40f)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.LYRICS) }
                }
            }
        }
        compose.onNodeWithText(str(R.string.settings_sections_look)).performScrollTo()
        compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - 900f) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/celular_5_ajustes_letra_secoes.png")
    }

    private val stage = StageUiState(
        false,
        listOf(StageSong("Hazard", "Richard Marx · 1991", (1..4).joinToString("\n\n") { lyrics }, false), StageSong(s("Malandragem"), "", "", false)),
        look = Look(fontSp = 34f),
    )

    // opened from a setlist: the handle of the setlist over the stage shows at the left edge
    private val stageInSet = stage.copy(
        live = true,
        setlist = br.app.stagebook.ui.stage.StageSetlist(s("Show de sábado"), listOf(SetlistShow.State.NOW, SetlistShow.State.NEXT), listOf(br.app.stagebook.ui.stage.StageRowFacts("A", 96), br.app.stagebook.ui.stage.StageRowFacts("G", 112, 2, true))),
    )

    // T13: scroll mode, at the 2nd step (the lyrics scrolled to the 1st line that didn't fit)
    @Test fun stageScrollTablet() = shoot("tablet_6_palco_rolar") {
        StageScreen(stage.copy(look = stage.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)), 0, 1, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test @Config(qualifiers = PHONE)
    fun stageScrollPhone() = shoot("celular_7_palco_rolar") {
        StageScreen(stage.copy(look = stage.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)), 0, 1, { _, _ -> }, onBack = {}, onMenu = {})
    }

    // Page card down to the Automatic zoom switch, whole: it sits at the end of the section
    private fun shootPageCard(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
                }
            }
        }
        val detail = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.settings_columns)
        compose.onNodeWithText(detail).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun settingsLyricsPagesTablet() = shootPageCard("tablet_5_ajustes_pagina")

    // Settings → Stage look → Screen: keep the screen on and Do not disturb on stage (user, 07/11), at the section's end
    @Test @Config(qualifiers = PHONE)
    fun settingsScreenCardPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(settings, SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PAGE) }
                }
            }
        }
        compose.onNodeWithText(str(R.string.settings_stage_dnd_detail)).performScrollTo()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/celular_5_ajustes_tela.png")
    }

    @Test fun settingsScreenCardTablet() = shootLyricsAt("tablet_5_ajustes_tela", settings, str(R.string.settings_stage_dnd_detail), extraUp = 150f, section = SettingsSection.PAGE)

    @Test @Config(qualifiers = PHONE)
    fun settingsLyricsPagesPhone() = shootPageCard("celular_5_ajustes_pagina")

    // the pinch's notice: the percent, Automatic and Default
    @Test @Config(qualifiers = PHONE)
    fun stageZoomBadgePhone() = stageZoomBadgeShot("celular_7_palco_zoom")

    @Test fun stageZoomBadgeTablet() = stageZoomBadgeShot("tablet_6_palco_zoom")

    private fun stageZoomBadgeShot(name: String) {
        compose.setContent { StagebookTheme { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) } }
        compose.onRoot().performTouchInput {
            pinch(center - Offset(100f, 0f), center - Offset(125f, 0f), center + Offset(100f, 0f), center + Offset(125f, 0f), durationMillis = 400)
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    // the Page card in Scroll mode, scrolled to its speed slider (the top of Lyrics looks the same in both modes)
    @Test fun settingsLyricsScrollTablet() {
        val look = settings.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)
        shootLyricsAt("tablet_5_ajustes_rolar", settings.copy(look = look), str(R.string.settings_auto_scroll, look.autoScroll), section = SettingsSection.PAGE)
    }

    @Test @Config(qualifiers = PHONE)
    fun settingsLyricsScrollPhone() {
        val look = settings.look.copy(stageMode = br.app.stagebook.data.model.StageMode.SCROLL)
        shootLyricsAt("celular_5_ajustes_rolar", settings.copy(look = look), str(R.string.settings_auto_scroll, look.autoScroll), extraUp = 200f, section = SettingsSection.PAGE)
    }

    /** Settings → Lyrics with [text] scrolled into view (and [extraUp] px more), so the capture shows that card. */
    private fun shootLyricsAt(name: String, state: SettingsUiState, text: String, extraUp: Float = 0f, section: SettingsSection = SettingsSection.LYRICS) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsPage { SettingsScreen(state, SettingsActions(), it, onLeave = {}, onMenu = {}, section = section) }
                }
            }
        }
        compose.onNodeWithText(text).performScrollTo()
        if (extraUp > 0f) compose.onRoot().performTouchInput { swipeUp(startY = centerY, endY = centerY - extraUp) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    // T22: tablature on stage (monospace, fitting the column)
    private val tabSong = s("{key: G}\n[Intro]\n{start_of_tab}\ne|-----------------0-----3-----5-----7-----8-----10----12-----|\nB|-------1-----3-----5-----6-----8-----10----12----13---------|\nG|---0-----2-----4-----5-----7-----9-----11----12-------------|\n{end_of_tab}\n\n[Verso 1]\n[G]Saio cedo pela [D]rua sem saber")

    @Test fun stageTabTablet() = shoot("tablet_6_palco_tab") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Com tablatura"), s("Banda Fictícia"), tabSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test @Config(qualifiers = PHONE)
    fun stageTabPhone() = shoot("celular_7_palco_tab") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Com tablatura"), s("Banda Fictícia"), tabSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test fun stageTablet() = shoot("tablet_6_palco") { StageScreen(stageInSet, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }

    // made-up chart (no real lyrics): chords above, a chords-only line, a ChordPro section and a comment
    private val chordSong = s("""
        {key: G}
        {capo: 2}
        [Intro]
        [G] [D] [Em] [C]

        [Verso 1]
        [G]Saio cedo pela [D]rua sem saber
        [Em]Onde a estrada vai [C]dar
        [G]Levo o violão e [D]um papel
        [Em]Pra cantar o que [C]sobrar

        {start_of_chorus}
        [C]Oh, [G]oh, ==[D]canta comigo==
        [C]Até o [D]sol voltar[G]
        {end_of_chorus}
        {c: Solo de sax}
        [Am7] [D7/F#] [G7M]
    """.trimIndent())

    @Test fun stageChordsTablet() = shoot("tablet_6_palco_cifra") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    // T08/T09: backing track and capo lit, first after the artist; the key after
    private val stageBadges = stage.copy(
        songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, track = s("faixa.ogg"))),
        look = stage.look.copy(chords = true, playerMode = true),
    )

    @Test fun stageBadgesTablet() = shoot("tablet_6_palco_capo_backing") { StageScreen(stageBadges, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }

    // T19: song with a backing track and the player off in essential mode: the play button and track badge go away
    @Test fun `player off - song with a backing track has no play`() {
        compose.setContent { StageScreen(stageBadges.copy(look = stageBadges.look.copy(playerMode = false)), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
        compose.onNodeWithContentDescription(str(R.string.stage_play)).assertDoesNotExist()
        compose.onNodeWithContentDescription(str(R.string.stage_track_pick)).assertDoesNotExist()
    }

    @Test fun `player on - song without a backing track shows no track button`() {
        compose.setContent { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
        compose.onNodeWithContentDescription(str(R.string.stage_track_pick)).assertDoesNotExist()
        compose.onNodeWithContentDescription(str(R.string.stage_play)).assertDoesNotExist()
    }

    @Test fun `player on - song with a backing track shows play`() {
        compose.setContent { StageScreen(stageBadges, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }
        compose.onNodeWithContentDescription(str(R.string.stage_play)).assertExists()
    }

    @Test @Config(qualifiers = PHONE)
    fun stageBadgesPhone() = shoot("celular_7_palco_capo_backing") { StageScreen(stageBadges, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }

    // a tap on "Key G" opens − and + for key and capo, without leaving the stage
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun stageKeyCapoPhone() = stageKeyCapoShot("celular_7_palco_tom_capo")

    @Test fun stageKeyCapoTablet() = stageKeyCapoShot("tablet_6_palco_tom_capo")

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun stageKeyCapoShot(name: String) {
        compose.setContent { StagebookTheme { StageScreen(stageBadges, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) } }
        compose.onNodeWithContentDescription(str(R.string.stage_key_desc, "G"), useUnmergedTree = true).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun stageChordsPhone() = shoot("celular_7_palco_cifra") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    // chord list at the top, with C in a chosen shape (barre on the 3rd): the list shows the chosen one
    private val chordSongDefined = "{define-guitar: C base-fret 3 frets x 1 3 3 3 1}\n" + chordSong

    @Test fun stageChordListTopTablet() = shoot("tablet_6_palco_acordes_topo") {
        StageScreen(
            stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSongDefined, false)), look = stage.look.copy(chordList = br.app.stagebook.data.model.ChordListPlace.TOP)),
            0, 0, { _, _ -> }, onBack = {},
        )
    }

    @Test @Config(qualifiers = PHONE)
    fun stageChordListTopPhone() = shoot("celular_7_palco_acordes_topo") {
        StageScreen(
            stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSongDefined, false)), look = stage.look.copy(chordList = br.app.stagebook.data.model.ChordListPlace.TOP)),
            0, 0, { _, _ -> }, onBack = {},
        )
    }

    @Test fun stageChordListBottomTablet() = shoot("tablet_7_palco_acordes_fim") {
        StageScreen(
            stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSongDefined, false)), look = stage.look.copy(chordList = br.app.stagebook.data.model.ChordListPlace.BOTTOM)),
            0, -1, { _, _ -> }, onBack = {},
        )
    }

    // player mode: no track (the button picks the file), with a track stopped and playing (Backing track icon at the
    // top)
    private val playerLook = Look(fontSp = 34f, playerMode = true)

    @Test fun stagePlayerNoTrackTablet() = shoot("tablet_11_player_sem_faixa") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test fun stagePlayerTrackTablet() = shoot("tablet_11_player_com_faixa") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    // the help's "Playing" figure: the tablet one showed the stopped track's play button (user, 16/11)
    @Test fun stagePlayerPlayingTablet() = shoot("tablet_11_player_tocando") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}, playing = true)
    }

    @Test @Config(qualifiers = PHONE)
    fun stagePlayerPlayingPhone() = shoot("celular_11_player_tocando") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}, playing = true)
    }

    // the USB interface away mid-song (user, 09/11): the track button shows it instead of Stop
    // the icon blinks: the picture is taken at its strongest (700 ms into the pulse), not at its faintest first frame
    private fun shootUsbAway(name: String) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {}, playing = true, usbAway = true)
                }
            }
        }
        compose.mainClock.advanceTimeBy(700)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun stagePlayerUsbAwayTablet() = shootUsbAway("tablet_11_player_usb_fora")

    @Test @Config(qualifiers = PHONE)
    fun stagePlayerUsbAwayPhone() = shootUsbAway("celular_11_player_usb_fora")

    // ---- journey: linking a track to a song (phone) ----
    @Test @Config(qualifiers = PHONE)
    fun journeyTrack1Settings() = shoot("jornada_faixa_1_ajustes_player") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(playerMode = true)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    @Test @Config(qualifiers = "pt-rBR-w1280dp-h960dp-land-hdpi")
    fun journeyTrack1SettingsTablet() = shoot("jornada_faixa_1_ajustes_player_tablet") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(playerMode = true)), SettingsActions(), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    // an interface plugged in that the app moved to Android's audio, and that is charging the device: the note under the
    // switch and the power warning only show with real hardware, so the state is given here (user, 09/11)
    private val usbInterfaceShown = br.app.stagebook.player.UsbOutputUi(name = "Mixer", android = true, remembered = true, auto = true, powered = true)

    @Test @Config(qualifiers = "pt-rBR-w412dp-h1300dp-port-xxhdpi")   // the USB card whole, no empty tail
    fun journeyTrack1bInterface() = shoot("jornada_faixa_1b_interface") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(playerMode = true)), SettingsActions(usb = usbInterfaceShown), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    @Test @Config(qualifiers = "pt-rBR-w1280dp-h960dp-land-hdpi")
    fun journeyTrack1bInterfaceTablet() = shoot("jornada_faixa_1b_interface_tablet") {
        SettingsPage { SettingsScreen(settings.copy(look = settings.look.copy(playerMode = true)), SettingsActions(usb = usbInterfaceShown), it, onLeave = {}, onMenu = {}, section = SettingsSection.PLAYER) }
    }

    // ---- mixer (over the stage): a 4-channel file, backing as a stereo pair and mono click on output 7 ----
    private val mixerLook = Look(
        playerMode = true,
        mixer = br.app.stagebook.domain.MixerConfig(
            channels = 4, eqDb = listOf(3f, 0f, -2f, 1.5f, 0f),
            output = br.app.stagebook.domain.OutputInfo("usb:1234:5678", "Interface USB", 10),
        )
            .withStrip(0) { it.copy(name = "Backing", stereo = true, eq = true, norm = br.app.stagebook.domain.NormMode.VOLUME, gainDb = -3f) }
            .withStrip(2) { it.copy(name = "Click", norm = br.app.stagebook.domain.NormMode.PEAK, center = true) }
            .withOutput(2, 6)
            .withStrip(3) { it.copy(name = s("Guia"), on = false) },
    )

    // playing: channel meters (the backing's 2nd side a bit lower, the click hitting the peak) and the spectrum
    private val mixerLevels = br.app.stagebook.domain.MixerLevels(
        br.app.stagebook.domain.Meters(
            listOf(-9f, -11f, -4f, -48f, -48f, -48f, -48f, -48f),
            listOf(-6f, -8f, -1.5f, -48f, -48f, -48f, -48f, -48f),
        ),
        List(br.app.stagebook.domain.Spectrum.BINS) { b -> -20f - b * 0.7f + 6f * kotlin.math.cos(b / 5f) },
        live = true,
    )

    @Test @Config(qualifiers = PHONE_TALL)
    fun mixerPhone() = shoot("jornada_mixer_1_celular") {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.m),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(br.app.stagebook.ui.theme.Spacing.m),
        ) {
            br.app.stagebook.ui.settings.MixerCard(mixerLook.mixer, {}, { mixerLevels }, true, {})
            br.app.stagebook.ui.settings.EqCard(mixerLook.mixer, {}, { mixerLevels }, true)
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun helpTipOpenPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    br.app.stagebook.ui.settings.MixerCard(mixerLook.mixer, {}, { mixerLevels }, false, {})
                }
            }
        }
        // the explanation is now the ⓘ next to the card title
        compose.onAllNodesWithContentDescription(str(R.string.help_how))[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_mixer_4_explicacao.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun normTipOpenPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.l)) {
                        br.app.stagebook.ui.components.MixerChannelForm(2, mixerLook.mixer.strip(2), pair = false, canPair = true, output = mixerLook.mixer.outputOf(2), outputs = mixerLook.mixer.output, onChange = {}, onOutput = {})
                    }
                }
            }
        }
        compose.onAllNodesWithText(str(R.string.mixer_norm_about))[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_mixer_5_sobre_normalizar.png")
    }

    // ---- scanning a setlist QR: review (found, uncertain, missing) ----
    private val scanReview = br.app.stagebook.ui.setlists.ScanUi.Review(
        s("Show de sábado"),
        listOf(
            br.app.stagebook.ui.setlists.ScanRow(s("Canção de teste"), s("Banda Fictícia"), true, listOf(br.app.stagebook.ui.setlists.SongRef("1", s("Canção de teste"), s("Banda Fictícia"), "G", 72, 2, true)), "1"),
            br.app.stagebook.ui.setlists.ScanRow(s("Noite clara"), s("Banda A"), false, listOf(
                br.app.stagebook.ui.setlists.SongRef("2", s("Noite Clara"), s("Banda A"), "Em", 96), br.app.stagebook.ui.setlists.SongRef("3", s("Noite Clara"), s("Banda B"), "A", 110, 0, true),
            ), null),
            br.app.stagebook.ui.setlists.ScanRow(s("Estrada longa"), s("Banda C"), true, listOf(br.app.stagebook.ui.setlists.SongRef("4", s("Estrada Longa"), s("Banda C"), "D", 84)), "4"),
            br.app.stagebook.ui.setlists.ScanRow(s("Música que não tenho"), s("Banda D"), false, emptyList(), null),
        ),
    )

    @Test @Config(qualifiers = PHONE)
    fun scanReviewPhone() = shoot("jornada_qr_2_conferir") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(scanReview, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {})
    }

    // queue: importing the missing ones for the setlist, searching the 1st site in the list (on Google, limited to the
    // site)
    private val importQueueSample get() = br.app.stagebook.data.ImportQueue.State(
        "x", s("Show de sábado"), listOf("1", null, "4", null),
        listOf(br.app.stagebook.data.ImportQueue.Item(s("Música que não tenho"), "", 1), br.app.stagebook.data.ImportQueue.Item(s("Outra que falta"), "", 3)), 3,
    )

    @Test @Config(qualifiers = PHONE)
    fun importQueuePhone() = shoot("jornada_qr_4_importar_fila") { ImportScreen(ImportUiState(), "", {}, {}, {}, queue = importQueueSample, queueSite = { "Cifra Club" }) }

    @Test fun importQueueTablet() = shoot("jornada_qr_4_importar_fila_tablet") { ImportScreen(ImportUiState(), "", {}, {}, {}, queue = importQueueSample, queueSite = { "Cifra Club" }) }

    // queue: the song that came from the site, in the editor, with its place in the queue and what saving does next
    @Composable
    private fun ImportQueueEditor() = SongEditorScreen(
        SongEditorUiState(false, EditorMode.IMPORTED_NEW, s("Música que não tenho"), s("Banda D"), "", chordSong), {}, {}, {}, {}, {}, {}, {}, cursor = 0,
        importStep = importQueueSample,
    )

    @Test @Config(qualifiers = PHONE)
    fun importQueueEditorPhone() = shoot("jornada_qr_5_importar_fila_editor") { ImportQueueEditor() }

    @Test fun importQueueEditorTablet() = shoot("jornada_qr_5_importar_fila_editor_tablet") { ImportQueueEditor() }

    // which setlist the checked songs go into: the sheet's content, as Share's
    private val setPicks get() = listOf(br.app.stagebook.ui.songs.SetPick("1", s("Show de sábado"), 12, "2026-11-28"), br.app.stagebook.ui.songs.SetPick("3", s("Casamento"), 20, "2026-12-05"))

    @Test @Config(qualifiers = PHONE)
    fun setPickSheetPhone() = shoot("jornada_setlist_6_das_musicas") { br.app.stagebook.ui.songs.SetPickOptions(setPicks, {}) }

    @Test fun setPickSheetTablet() = shoot("jornada_setlist_6_das_musicas_tablet") {
        androidx.compose.foundation.layout.Column(Modifier.width(640.dp)) { br.app.stagebook.ui.songs.SetPickOptions(setPicks, {}) }
    }

    // ---- share: the sheet (with and without internet) and the ready code ----
    @Test @Config(qualifiers = PHONE)
    fun shareSheetPhone() = shoot("jornada_compartilhar_1_folha") {
        androidx.compose.foundation.layout.Column {
            br.app.stagebook.ui.share.ShareOptions(12, online = true, onQr = {}, onInternet = {}, band = 2)
            androidx.compose.material3.HorizontalDivider(androidx.compose.ui.Modifier.padding(vertical = br.app.stagebook.ui.theme.Spacing.l))
            br.app.stagebook.ui.share.ShareOptions(12, online = false, onQr = {}, onInternet = {})
        }
    }

    @Test fun shareSheetTablet() = shoot("jornada_compartilhar_1_folha_tablet") {
        androidx.compose.foundation.layout.Column(Modifier.width(640.dp)) {
            br.app.stagebook.ui.share.ShareOptions(12, online = true, onQr = {}, onInternet = {}, band = 2)
            androidx.compose.material3.HorizontalDivider(androidx.compose.ui.Modifier.padding(vertical = br.app.stagebook.ui.theme.Spacing.l))
            br.app.stagebook.ui.share.ShareOptions(12, online = false, onQr = {}, onInternet = {})
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun shareCodePhone() = shoot("jornada_compartilhar_2_codigo") {
        androidx.compose.material3.Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.l)) {
                androidx.compose.material3.Text(str(R.string.share_sent), style = MaterialTheme.typography.headlineSmall)
                br.app.stagebook.ui.share.CodeBox(
                    br.app.stagebook.ui.share.CloudUi.Sent(
                        s("47-violao-lua"), s("Show de sábado"), 12, 0,
                        br.app.stagebook.domain.QrEncoder.encode(br.app.stagebook.domain.ShareCode.qrText(s("47-violao-lua")).toByteArray(), 600).asImageBitmap(),
                        joined = listOf(s("Celular da Ana")),
                    ),
                )
            }
        }
    }

    @Test fun shareCodeTablet() = shoot("jornada_compartilhar_2_codigo_tablet") {
        Box(Modifier.width(640.dp)) {
            androidx.compose.material3.Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.l)) {
                    androidx.compose.material3.Text(str(R.string.share_sent), style = MaterialTheme.typography.headlineSmall)
                    br.app.stagebook.ui.share.CodeBox(
                        br.app.stagebook.ui.share.CloudUi.Sent(
                            s("47-violao-lua"), s("Show de sábado"), 12, 0,
                            br.app.stagebook.domain.QrEncoder.encode(br.app.stagebook.domain.ShareCode.qrText(s("47-violao-lua")).toByteArray(), 600).asImageBitmap(),
                            joined = listOf(s("Celular da Ana")),
                        ),
                    )
                }
            }
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun receiveCodeReviewPhone() = shoot("jornada_compartilhar_3_receber") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(rows = scanReview.rows.mapIndexed { i, r -> if (i == 3) r.copy(carried = true) else r }, breaks = listOf(2)),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, byCode = true,
        )
    }

    @Test fun receiveCodeReviewTablet() = shoot("jornada_compartilhar_3_receber_tablet") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(rows = scanReview.rows.mapIndexed { i, r -> if (i == 3) r.copy(carried = true) else r }, breaks = listOf(2)),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, byCode = true,
        )
    }

    // ---- loose songs: selection on the Songs tab and the receiver ----
    @Test @Config(qualifiers = PHONE)
    fun songsSelectPhone() = shoot("jornada_musicas_1_selecao") {
        DrawerShot(HomeTab.SONGS) {
            br.app.stagebook.ui.songs.SongsScreen(songs, "", {}, {}, {}, {}, it, initialSelection = songs.songs.take(2).map { s -> s.id })
        }
    }

    @Test fun songsSelectTablet() = shoot("jornada_musicas_1_selecao_tablet") {
        DrawerShot(HomeTab.SONGS) {
            br.app.stagebook.ui.songs.SongsScreen(songs, "", {}, {}, {}, {}, it, initialSelection = songs.songs.take(2).map { s -> s.id })
        }
    }

    // one song selected and Delete tapped: the question names the song
    private fun deleteOne(name: String) = journey(name, {
        DrawerShot(HomeTab.SONGS) {
            br.app.stagebook.ui.songs.SongsScreen(songs, "", {}, {}, {}, {}, it, initialSelection = songs.songs.take(1).map { s -> s.id })
        }
    }) {
        compose.onNodeWithContentDescription(str(R.string.action_delete)).performClick()
    }

    @Test @Config(qualifiers = PHONE)
    fun songsDeleteOnePhone() = deleteOne("jornada_musicas_2_apagar")

    @Test fun songsDeleteOneTablet() = deleteOne("jornada_musicas_2_apagar_tablet")

    // the Import menu open on the Songs tab: sites, QR and code
    @Test @Config(qualifiers = PHONE)
    fun importMenuPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    DrawerShot(HomeTab.SONGS) { br.app.stagebook.ui.songs.SongsScreen(songs, "", {}, {}, {}, {}, it, received = 2, onSync = {}, onImportPdfs = {}, onImportPdfSites = {}) }
                }
            }
        }
        compose.onNodeWithContentDescription(str(R.string.add_menu)).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_importar_menu.png")
    }

    @Test fun importMenuTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    DrawerShot(HomeTab.SONGS) { br.app.stagebook.ui.songs.SongsScreen(songs, "", {}, {}, {}, {}, it, received = 2, onSync = {}, onImportPdfs = {}, onImportPdfSites = {}) }
                }
            }
        }
        compose.onNodeWithContentDescription(str(R.string.add_menu)).performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_importar_menu_tablet.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun songsReceivedPhone() = shoot("jornada_musicas_2_recebidas") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(
                name = "", songsOnly = true,
                rows = scanReview.rows.mapIndexed { i, r -> if (i == 1 || i == 3) r.copy(carried = true) else r },
            ),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, byCode = true,
        )
    }

    // ---- band on the local network: Settings → Band (on the network: one in the band, one request waiting, one new)
    // ----
    private val bandSample = br.app.stagebook.ui.band.BandUi(
        name = s("Meu tablet"), wifi = true, searching = true,
        nearby = listOf(
            br.app.stagebook.ui.band.NearbyUi("1", s("Celular da Ana"), member = true),
            br.app.stagebook.ui.band.NearbyUi("2", s("Teclado do Caio"), member = false, join = br.app.stagebook.data.BandLink.Join.WAITING),
            br.app.stagebook.ui.band.NearbyUi("3", s("Baixo"), member = false),
            br.app.stagebook.ui.band.NearbyUi("4", s("Bateria"), member = true, otherVersion = "0.2.90"),
        ),
        // Beto isn't on this Wi-Fi now: the empty ring next to the lit dots (user, 07/11)
        members = listOf(
            br.app.stagebook.ui.band.MemberUi("1", s("Celular da Ana"), 0),
            br.app.stagebook.ui.band.MemberUi("4", s("Bateria"), 0),
            br.app.stagebook.ui.band.MemberUi("5", s("Tablet do Beto"), 0),
        ),
    )

    @Test @Config(qualifiers = "pt-rBR-w412dp-h1600dp-port-xxhdpi")
    fun bandPhone() = shoot("jornada_banda_1_ajustes") {
        SettingsPage { SettingsScreen(settings, SettingsActions(band = bandSample), it, onLeave = {}, onMenu = {}, section = SettingsSection.BAND) }
    }

    @Test @Config(qualifiers = "pt-rBR-w1280dp-h900dp-land-hdpi")
    fun bandTablet() = shoot("jornada_banda_1_ajustes_tablet") {
        SettingsPage { SettingsScreen(settings, SettingsActions(band = bandSample), it, onLeave = {}, onMenu = {}, section = SettingsSection.BAND) }
    }

    // an invite over the internet opens the receive screen on it (user, 07/11)
    @Test @Config(qualifiers = PHONE)
    fun bandInvitePhone() = shoot("jornada_banda_6_convite") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            br.app.stagebook.ui.setlists.ScanUi.Invite("Ana"), true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {},
        )
    }

    @Test fun bandInviteTablet() = shoot("jornada_banda_6_convite_tablet") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            br.app.stagebook.ui.setlists.ScanUi.Invite("Ana"), true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {},
        )
    }

    @Test @Config(qualifiers = PHONE)
    fun bandListPhone() = shoot("jornada_banda_2_lista_ajustes") {
        DrawerShot(HomeTab.SETTINGS) { br.app.stagebook.ui.settings.SettingsMenu(settings, { _, _ -> }, it, band = bandSample) }
    }

    // ---- part 2: sending to the band (sheet) and the notice on the tabs with the number on the icon ----
    @Test @Config(qualifiers = PHONE)
    fun shareBandPhone() = shoot("jornada_banda_3_compartilhar") {
        br.app.stagebook.ui.share.ShareOptions(12, online = true, onQr = {}, onInternet = {}, band = 2)
    }

    // the sheet as wide as on a tablet (the bottom sheet stops at 640dp)
    @Test fun shareBandTablet() = shoot("jornada_banda_3_compartilhar_tablet") {
        Box(Modifier.width(640.dp)) { br.app.stagebook.ui.share.ShareOptions(12, online = true, onQr = {}, onInternet = {}, band = 2) }
    }

    @Test @Config(qualifiers = PHONE)
    fun inboxBannerPhone() = shoot("jornada_banda_4_aviso") {
        // the band's count next to the title, with the leaf of essential mode (user, 01/11: icons, not strips)
        androidx.compose.runtime.CompositionLocalProvider(br.app.stagebook.ui.components.LocalHomeStatus provides br.app.stagebook.ui.components.HomeStatus(true, 3, {}, {}, "http://192.168.0.10:8090")) {
            DrawerShot(HomeTab.SETLISTS, badges = mapOf(HomeTab.SETLISTS to 1, HomeTab.SONGS to 2)) {
                SetlistsScreen(SetlistsUiState(false, listOf(SetlistRowUi("1", s("Show de sábado"), 5, "2026-11-14"), SetlistRowUi("2", "18/10/2026 20:30", 6, "2026-10-18"))), {}, {}, {}, {}, it)
            }
        }
    }

    @Test fun inboxBannerTablet() = shoot("jornada_banda_4_aviso_tablet") {
        androidx.compose.runtime.CompositionLocalProvider(br.app.stagebook.ui.components.LocalHomeStatus provides br.app.stagebook.ui.components.HomeStatus(true, 3, {}, {}, "http://192.168.0.10:8090")) {
            DrawerShot(HomeTab.SETLISTS, badges = mapOf(HomeTab.SETLISTS to 1, HomeTab.SONGS to 2)) {
                SetlistsScreen(SetlistsUiState(false, listOf(SetlistRowUi("1", s("Show de sábado"), 5, "2026-11-14"), SetlistRowUi("2", "18/10/2026 20:30", 6, "2026-10-18"))), {}, {}, {}, {}, it)
            }
        }
    }


    @Test @Config(qualifiers = PHONE)
    fun scanAskBandPhone() = shoot("jornada_banda_5_pedir") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(rows = scanReview.rows + br.app.stagebook.ui.setlists.ScanRow(s("Outra que faltava"), s("Banda F"), false, emptyList(), null, carried = true, fromBand = true)),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, band = 2,
        )
    }

    @Test @Config(qualifiers = PHONE)
    fun scanVersionsPhone() = shoot("jornada_conferencia_versoes") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(
                name = "", songsOnly = true,
                rows = listOf(
                    br.app.stagebook.ui.setlists.ScanRow(s("Canção de teste"), s("Banda Fictícia"), true, listOf(br.app.stagebook.ui.setlists.SongRef("1", s("Canção de teste"), s("Banda Fictícia"), "G", 72, 2, true)), "1", differs = true),
                    br.app.stagebook.ui.setlists.ScanRow(s("Estrada longa"), s("Banda C"), true, listOf(br.app.stagebook.ui.setlists.SongRef("4", s("Estrada longa"), s("Banda C"), "D", 84)), "4", differs = true, useIncoming = true),
                    br.app.stagebook.ui.setlists.ScanRow(s("Noite clara"), s("Banda A"), true, listOf(br.app.stagebook.ui.setlists.SongRef("2", s("Noite clara"), s("Banda A"), "Em", 96)), "2"),
                    br.app.stagebook.ui.setlists.ScanRow(s("Música nova"), s("Banda E"), false, emptyList(), null, carried = true, fromBand = true),
                ),
            ),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, fromName = s("Celular da Ana"),
        )
    }

    @Test fun scanVersionsTablet() = shoot("jornada_conferencia_versoes_tablet") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(
                name = "", songsOnly = true,
                rows = listOf(
                    br.app.stagebook.ui.setlists.ScanRow(s("Canção de teste"), s("Banda Fictícia"), true, listOf(br.app.stagebook.ui.setlists.SongRef("1", s("Canção de teste"), s("Banda Fictícia"), "G", 72, 2, true)), "1", differs = true),
                    br.app.stagebook.ui.setlists.ScanRow(s("Estrada longa"), s("Banda C"), true, listOf(br.app.stagebook.ui.setlists.SongRef("4", s("Estrada longa"), s("Banda C"), "D", 84)), "4", differs = true, useIncoming = true),
                    br.app.stagebook.ui.setlists.ScanRow(s("Noite clara"), s("Banda A"), true, listOf(br.app.stagebook.ui.setlists.SongRef("2", s("Noite clara"), s("Banda A"), "Em", 96)), "2"),
                    br.app.stagebook.ui.setlists.ScanRow(s("Música nova"), s("Banda E"), false, emptyList(), null, carried = true, fromBand = true),
                ),
            ),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, fromName = s("Celular da Ana"),
        )
    }

    @Test @Config(qualifiers = PHONE)
    fun scanLyricsOnlyPhone() = shoot("jornada_conferencia_so_letra") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            scanReview.copy(
                rows = listOf(
                    br.app.stagebook.ui.setlists.ScanRow(s("Canção de teste"), s("Banda Fictícia"), true, listOf(br.app.stagebook.ui.setlists.SongRef("1", s("Canção de teste"), s("Banda Fictícia"), "G", 72, 2, true)), "1"),
                    br.app.stagebook.ui.setlists.ScanRow(s("Canção de exemplo"), s("Banda G"), false, emptyList(), null, carried = true, fromBand = true, lyricsOnly = true),
                    br.app.stagebook.ui.setlists.ScanRow(s("Outra canção"), s("Banda H"), false, emptyList(), null, wantChords = true),
                ),
            ),
            true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {}, fromName = s("Celular da Ana"),
        )
    }

    // leaving the review without creating: the app asks first
    private fun scanLeave(name: String) {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    br.app.stagebook.ui.setlists.ScanSetlistScreen(scanReview, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {})
                }
            }
        }
        compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(str(R.string.action_back)))[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test @Config(qualifiers = PHONE) fun scanLeavePhone() = scanLeave("jornada_conferencia_sair")
    @Test fun scanLeaveTablet() = scanLeave("jornada_conferencia_sair_tablet")

    @Test @Config(qualifiers = PHONE)
    fun scanCreateWarningPhone() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    br.app.stagebook.ui.setlists.ScanSetlistScreen(scanReview, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {})
                }
            }
        }
        compose.onAllNodesWithText(str(R.string.scan_create))[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_conferencia_criar_aviso.png")
    }

    @Test fun scanCreateWarningTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    br.app.stagebook.ui.setlists.ScanSetlistScreen(scanReview, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {})
                }
            }
        }
        compose.onAllNodesWithText(str(R.string.scan_create))[0].performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$SHOTS_DIR/jornada_conferencia_criar_aviso_tablet.png")
    }

    @Test @Config(qualifiers = PHONE)
    fun scanCameraPhone() = shoot("jornada_qr_1_camera") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(
            br.app.stagebook.ui.setlists.ScanUi.Scanning(br.app.stagebook.ui.setlists.ScanProblem.INCOMPLETE), true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {},
        )
    }

    // a song is missing: the three ways to get it, in the order they're offered
    @Test @Config(qualifiers = PHONE)
    fun scanMissingOptionsPhone() = shoot("jornada_qr_4_faltam") {
        br.app.stagebook.ui.setlists.MissingOptions(listOf(s("Música que não tenho")), band = 2, asking = false, internetFrom = "Ana", canImport = true, {}, {}, {})
    }

    @Test fun scanMissingOptionsTablet() = shoot("jornada_qr_5_faltam_tablet") {
        androidx.compose.foundation.layout.Column(Modifier.width(640.dp)) {
            br.app.stagebook.ui.setlists.MissingOptions(listOf(s("Música que não tenho")), band = 2, asking = false, internetFrom = "Ana", canImport = true, {}, {}, {})
        }
    }

    @Test fun scanReviewTablet() = shoot("jornada_qr_3_conferir_tablet") {
        br.app.stagebook.ui.setlists.ScanSetlistScreen(scanReview, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, {})
    }

    @Test @Config(qualifiers = PHONE)
    fun mixerEditPhone() = shoot("jornada_mixer_3_editar_canal") {
        androidx.compose.material3.Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.l)) {
                androidx.compose.material3.Text(str(R.string.mixer_channel, 3), style = MaterialTheme.typography.headlineSmall)
                br.app.stagebook.ui.components.MixerChannelForm(2, mixerLook.mixer.strip(2), pair = false, canPair = true, output = mixerLook.mixer.outputOf(2), outputs = mixerLook.mixer.output, onChange = {}, onOutput = {})
            }
        }
    }

    // on a tablet the channel opens as a window over the mixer
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun mixerEditTablet() {
        compose.setContent {
            StagebookTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Column(
                        androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.m),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(br.app.stagebook.ui.theme.Spacing.m),
                    ) {
                        br.app.stagebook.ui.settings.MixerCard(mixerLook.mixer, {}, { mixerLevels }, true, {})
                        br.app.stagebook.ui.settings.EqCard(mixerLook.mixer, {}, { mixerLevels }, true)
                    }
                }
                br.app.stagebook.ui.components.MixerChannelEditor(2, mixerLook.mixer.strip(2), pair = false, canPair = true, output = mixerLook.mixer.outputOf(2), outputs = mixerLook.mixer.output, onChange = {}, onOutput = {}, onDismiss = {})
            }
        }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/jornada_mixer_3_editar_canal_tablet.png")
    }

    @Test @Config(qualifiers = TABLET_TALL)
    fun mixerTablet() = shoot("jornada_mixer_2_tablet") {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.m),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(br.app.stagebook.ui.theme.Spacing.m),
        ) {
            br.app.stagebook.ui.settings.MixerCard(mixerLook.mixer, {}, { mixerLevels }, true, {})
            br.app.stagebook.ui.settings.EqCard(mixerLook.mixer, {}, { mixerLevels }, true)
        }
    }

    // the song's mixer and equalizer, opened over the stage (user, 01/11): the sheet as it opens, and its whole content
    @Test fun songMixerSheetTablet() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = mixerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
            }
        }
        compose.onNodeWithContentDescription(str(R.string.stage_play)).performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText(str(R.string.stage_mixer_open)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/jornada_eq_musica_1_aberto.png")
    }

    @Test @Config(qualifiers = TABLET_TALL)
    fun songMixerContentTablet() = shoot("jornada_eq_musica_2_inteiro") { SongMixerContent() }

    @Test @Config(qualifiers = PHONE_TALL)
    fun songMixerContentPhone() = shoot("jornada_eq_musica_2_inteiro_celular") { SongMixerContent() }

    @Composable
    private fun SongMixerContent() {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.padding(br.app.stagebook.ui.theme.Spacing.m),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(br.app.stagebook.ui.theme.Spacing.m),
        ) {
            androidx.compose.material3.Text(str(R.string.stage_mix_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            br.app.stagebook.ui.settings.MixerCard(mixerLook.mixer, {}, { mixerLevels }, true, {})
            br.app.stagebook.ui.settings.EqCard(mixerLook.mixer, {}, { mixerLevels }, true)
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun journeyTrack2NoTrack() = shoot("jornada_faixa_2_palco_sem_faixa") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test @Config(qualifiers = PHONE)
    fun journeyTrack3WithTrack() = shoot("jornada_faixa_3_palco_com_faixa") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    /** Long press on play: the menu to change or remove the track (opens in another window). */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test @Config(qualifiers = PHONE)
    fun journeyTrack4Menu() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
            }
        }
        compose.onNodeWithContentDescription(str(R.string.stage_play)).performTouchInput { longClick() }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/jornada_faixa_4_menu.png")
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test fun journeyTrack4MenuTablet() {
        compose.setContent {
            StagebookTheme {
                StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false, id = "1", track = "1.ogg")), look = playerLook), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
            }
        }
        compose.onNodeWithContentDescription(str(R.string.stage_play)).performTouchInput { longClick() }
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/jornada_faixa_4_menu_tablet.png")
    }

    @Test fun stageLyricsOnlyTablet() = shoot("tablet_6_palco_so_letra") {
        StageScreen(stage.copy(songs = listOf(StageSong(s("Canção de teste"), s("Banda Fictícia"), chordSong, false)), look = stage.look.copy(chords = false)), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    @Test fun stageTabletOneColumn() = shoot("tablet_6_palco_1coluna") {
        StageScreen(stage.copy(look = stage.look.copy(columns = br.app.stagebook.data.model.StageColumns.ONE)), 0, 0, { _, _ -> })
    }

    @Test fun stageTabletLastPage() = shoot("tablet_7_palco_ultima") { StageScreen(stage, 0, -1, { _, _ -> }, onBack = {}, onMenu = {}) }

    // Fire in portrait
    @Test @Config(qualifiers = TABLET_PORTRAIT)
    fun homeSongsTabletPortrait() = shoot("tablet_em_pe_1_musicas") { DrawerShot(HomeTab.SONGS) { Songs(it) } }

    @Test @Config(qualifiers = TABLET_PORTRAIT)
    fun stageTabletPortrait() = shoot("tablet_em_pe_6_palco") { StageScreen(stage, 0, 0, { _, _ -> }, onBack = {}, onMenu = {}) }

    // a band link tapped on stage waits: the notice floats over the stage (user, 08/11)
    @Test @Config(qualifiers = PHONE)
    fun stageLinkKeptPhone() = shoot("celular_7_palco_link_guardado") { StageLinkKept() }

    @Test fun stageLinkKeptTablet() = shoot("tablet_6_palco_link_guardado") { StageLinkKept() }

    @Composable
    private fun StageLinkKept() {
        Box(Modifier.fillMaxSize()) {
            StageScreen(stage, 0, 1, { _, _ -> }, onBack = {}, onMenu = {})
            androidx.compose.material3.Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
                androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.stage_link_kept))
            }
        }
    }

    @Test @Config(qualifiers = PHONE)
    fun stagePhone() = shoot("celular_7_palco") { StageScreen(stageInSet, 0, 1, { _, _ -> }, onBack = {}, onMenu = {}) }

    // a long section title that wraps on a phone: one pill per drawn line (audit 03/11)
    @Test @Config(qualifiers = PHONE)
    fun stageLongSectionPhone() = shoot("celular_7_palco_secao_longa") {
        val text = s("{c: Solo de guitarra com o teclado dobrando a melodia}\nPrimeira linha da letra de exemplo")
        StageScreen(stage.copy(songs = listOf(StageSong("Hazard", "Richard Marx · 1991", text, false))), 0, 0, { _, _ -> }, onBack = {}, onMenu = {})
    }

    // the tag filter open: several ticked at once, and with large system text (user, 01/11)
    // a dozen and a half, as a real library has: side by side they still fit the menu without scrolling (user, 30/11)
    private val tagged = songs.copy(
        tags = listOf("60", "70", "80", "90", "2000", s("Abertura de show"), s("Balada"), "Blues", "Classic", "Grunge", s("Infantil"), s("Internacional"), s("Lenta"), s("Nacional"), "Pop", "Rock", s("Rock anos 80")),
        chosenTags = setOf(s("Nacional"), s("Rock anos 80")),
    )

    private fun tagFilterOpen(name: String, fontScale: Float) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                StagebookTheme { Surface(color = MaterialTheme.colorScheme.background) { DrawerShot(HomeTab.SONGS) { SongsScreen(tagged, "", {}, {}, {}, {}, it) } } }
            }
        }
        // the one field of what shows and the order (user, 19/11), opened by its label
        compose.onNodeWithText(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().getString(R.string.songs_filter)).performClick()
        compose.waitForIdle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("$SHOTS_DIR/$name.png")
    }

    @Test fun tagFilterOpenTablet() = tagFilterOpen("tablet_1_musicas_tags_abertas", 1f)

    @Test @Config(qualifiers = PHONE)
    fun tagFilterOpenPhone() = tagFilterOpen("celular_1_musicas_tags_abertas", 1f)

    @Test fun tagFilterOpenTabletBigText() = tagFilterOpen("tablet_1_musicas_tags_abertas_texto_grande", 1.6f)

    @Test @Config(qualifiers = PHONE)
    fun tagFilterOpenPhoneBigText() = tagFilterOpen("celular_1_musicas_tags_abertas_texto_grande", 1.6f)

}

// Fire HD 10 (2019, 9th gen): 1920x1200 at 1.5x (hdpi) = 1280x800 dp; the app hides the bars
// texts by id: the same test clicks the right thing with the app in Portuguese or English (captures folder, T39)
private fun str(id: Int, vararg args: Any): String =
    androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(id, *args)

// where the captures go and in which language (-PshotsDir, -PshotsLang; empty = the usual folder, Portuguese)
private val SHOTS_DIR = System.getProperty("shots.dir")?.takeIf { it.isNotEmpty() } ?: "build/outputs/roborazzi"
private val SHOTS_LANG = System.getProperty("shots.lang")?.takeIf { it.isNotEmpty() }

// the sample data in the English captures: the longest first, so a title isn't caught by a shorter one
private val SAMPLES_EN = listOf(
    "{c: Solo de guitarra com o teclado dobrando a melodia}" to "{c: Guitar solo with the keyboard doubling the melody}",
    "Segunda linha ==um pouco mais comprida== que a outra" to "Second line ==a little longer== than the other",
    "Os ajustes do arquivo substituem os daqui." to "The file's settings replace the ones here.",
    "[G]Saio cedo pela [D]rua sem saber" to "[G]Leaving early down the [D]road I go",
    "Primeira linha da letra de exemplo" to "First line of the sample lyrics",
    "[C]Oh, [G]oh, ==[D]canta comigo==" to "[C]Oh, [G]oh, ==[D]sing with me==",
    "[Em]Pra cantar o que [C]sobrar" to "[Em]For whatever's left to [C]sing",
    "[G]Levo o violão e [D]um papel" to "[G]Just a guitar and [D]a page",
    "[Em]Onde a estrada vai [C]dar" to "[Em]Where it ends I do not [C]know",
    "Canção de teste (playback)" to "Test song (playback)",
    "[C]Até o [D]sol voltar[G]" to "[C]Till the [D]sun comes back[G]",
    "O refrão aparece aqui" to "The chorus shows up here",
    "E repete mais uma vez" to "And repeats once more",
    "Música que não tenho" to "A song I don't have",
    "Outra [A7(4)]linha" to "Another [A7(4)]line",
    "Outra que faltava" to "The other missing song",
    "Linha de [G]teste" to "Test [G]line",
    "Canção de exemplo" to "Sample song",
    "{c: Solo de sax}" to "{c: Sax solo}",
    "Mais uma estrofe" to "One more verse",
    "Abertura de show" to "Show opener",
    "Teclado do Caio" to "Caio's keyboard",
    "Outra que falta" to "Another missing song",
    "Canção de teste" to "Test song",
    "Com outra linha" to "With another line",
    "Celular do Caio" to "Caio's phone",
    "Show de sábado" to "Saturday show",
    "Casamento" to "Wedding",
    "Ensaio" to "Rehearsal",
    "Celular da Ana" to "Ana's phone",
    "Terceira linha" to "Third line",
    "Banda Fictícia" to "Fictional Band",
    "Tablet do Beto" to "Beto's tablet",
    "Estrada Longa" to "Long Road",
    "Abrir arquivo" to "Open file",
    "Abrir" to "Open",
    "47-violao-lua" to "47-guitar-moon",
    "Estrada longa" to "Long road",
    "Com tablatura" to "With tablature",
    "Internacional" to "International",
    "Rock anos 80" to "80s rock",
    "Outra canção" to "Another song",
    "Noite clara" to "Clear night",
    "Nacional +1" to "Local +1",
    "Noite Clara" to "Clear Night",
    "Música nova" to "New song",
    "Meu tablet" to "My tablet",
    "E a última" to "And the last one",
    "[Verso 1]" to "[Verse 1]",
    "faixa.ogg" to "track.ogg",
    "Nacional" to "Local",
    "Bateria" to "Drums",
    "Lenta" to "Slow",
    "Baixo" to "Bass",
    "Guia" to "Guide",
    // real Brazilian songs in the lists: English ones in the English help (user, 22/11)
    "Garota de Ipanema" to "The Girl from Ipanema",
    "Tempo Perdido" to "Creep",
    "Legião Urbana" to "Radiohead",
    "Por Enquanto" to "High and Dry",
    "Malandragem" to "Wonderwall",
    "Cássia Eller" to "Oasis",
    "Voz" to "Vocals",
    // last: "Banda Fictícia" above is already done by now
    "Banda " to "Band ",
)

/** Sample data in the language of the capture: the English help shows no Portuguese songs. */
private fun s(text: String) = if (SHOTS_LANG?.startsWith("en") == true) SAMPLES_EN.fold(text) { acc, (pt, en) -> acc.replace(pt, en) } else text

private const val TABLET = "pt-rBR-w1280dp-h800dp-land-hdpi"
private const val TABLET_PORTRAIT = "pt-rBR-w800dp-h1280dp-port-hdpi"
private const val PHONE = "pt-rBR-w412dp-h915dp-port-xxhdpi"
private const val PHONE_TALL = "pt-rBR-w412dp-h3000dp-port-xxhdpi"     // the whole screen, no scrolling
private const val TABLET_TALL = "pt-rBR-w1280dp-h2000dp-port-hdpi"
