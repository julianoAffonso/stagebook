package br.app.stagebook.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.app.stagebook.ui.drawer.SetlistRequest
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import br.app.stagebook.ui.drawer.DrawerControl
import br.app.stagebook.ui.drawer.LocalDrawer
import br.app.stagebook.ui.home.HomeScreen
import br.app.stagebook.ui.home.StartViewModel
import br.app.stagebook.ui.theme.Sizes
import kotlinx.coroutines.launch

/** The drawer takes this much of a phone's width (user, 15/11); the room left shows the stage dimmed, and a tap on it closes the drawer. */
private const val DRAWER_SHARE = 0.87f
private val DRAWER_MAX = 420.dp
private val PINNED_WIDTH = 360.dp

/**
 * The library drawer around the app's screens (the stage is behind it): Songs, Setlists and the way to Settings, as
 * SongbookPro's side menu. Only the stage's first button opens it (an edge gesture would turn songs in the middle of a
 * show); pinned, on a wide screen, it stays open beside the stage. Choosing something closes it and goes there.
 */
@Composable
internal fun LibraryDrawerHost(
    nav: NavController, onShown: (Boolean) -> Unit = {}, openNow: Boolean = false, onOpenedNow: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val guard = remember { br.app.stagebook.ui.drawer.DrawerGuard() }
    // a scrim tap or a swipe that would close it goes through the guard too (and a touch the filter just spent stays there)
    val state = rememberDrawerState(DrawerValue.Closed, confirmStateChange = { v -> !(v == DrawerValue.Closed && (guard.scrimHeld() || guard.asks?.invoke() == true)) })
    val scope = rememberCoroutineScope()
    val start: StartViewModel = hiltViewModel()
    val pinned by start.pinned.collectAsStateWithLifecycle()
    val handleRight by start.handleRight.collectAsStateWithLifecycle()
    val width = LocalConfiguration.current.screenWidthDp
    val wide = width >= Sizes.pinBreakpoint.value
    // pinned beside the stage only where there is a stage to be beside: the editor and the importer are whole screens (a
    // tap in the list there would take the stage in place of what was being typed)
    val destination by nav.currentBackStackEntryAsState()
    val besideStage = destination?.destination.menuBeside()
    val fixed = pinned && wide && besideStage
    // something outside asks the drawer to show a setlist (the stage's menu, a setlist just received or imported)
    var request by remember { mutableStateOf<SetlistRequest?>(null) }
    val drawer = remember(state, fixed) {
        DrawerControl(
            { scope.launch { state.open() } }, { if (guard.asks?.invoke() != true) scope.launch { state.close() } }, pinned = fixed,
            openSetlist = { id, share -> request = SetlistRequest(id, share); scope.launch { state.open() } },
            editSetlist = { id -> request = SetlistRequest(id, edit = true); if (!fixed) scope.launch { state.open() } },
            isOpen = { state.isOpen && !fixed },
        )
    }
    // pinned, the sheet is not a sheet any more: it closes by itself (a left-open state held the pedal and Back for good)
    LaunchedEffect(fixed) { if (fixed) state.snapTo(DrawerValue.Closed) }
    OpenWhenAsked(state, openNow, fixed, onOpenedNow)
    // a whole screen opened from outside the menu (the band strip's "Import the missing ones") must not stay hidden behind it:
    // the importer opened under the open menu, and nothing seemed to happen (device test 16/11)
    MenuNotOverScreen(state, besideStage) { nav.currentDestination.menuBeside() }
    val open = state.isOpen && !fixed
    val shown = !fixed && (state.currentValue != DrawerValue.Closed || state.targetValue != DrawerValue.Closed)
    LaunchedEffect(shown) { onShown(shown) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onShown(false) } }
    BackHandler(enabled = open) { drawer.close() }
    // the leader's song waits while the drawer is open over the stage (a setlist is being looked at, or songs picked: the
    // stage behind it must not be replaced under the person's hands): a window of ours is open, as for a menu. Pinned, the
    // stage is in view and goes on following
    br.app.stagebook.ui.components.FollowBusyWhile(open, window = false)   // the menu is not a window: Android's bar stays hidden
    // and the pedal does not turn the stage behind it (composed only while it is open: the last handler registered gets the press)
    val pedalKeys by start.pedalKeys.collectAsStateWithLifecycle()
    // (a text field of the menu being typed in: Compose's view says so, asked at each press)
    val menuView = androidx.compose.ui.platform.LocalView.current
    if (open) br.app.stagebook.ui.PedalHandler { press -> br.app.stagebook.domain.pedalTakenByDrawer(press, pedalKeys, typing = menuView.onCheckIsTextEditor()) }

    // a tap only counts while the screen under it is in front (a double tap would open two screens)
    fun go(block: () -> Unit) {
        if (nav.currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != true) return
        if (!fixed) drawer.close()
        block()
    }
    // a song or a setlist opens as the stage, in place of the one open (or of the empty screen at the start)
    fun openStage(route: Stage) = go {
        val atStart = nav.currentDestination?.hasRoute<Home>() == true
        nav.navigate(route) {
            if (atStart) popUpTo<Home> { inclusive = true } else popUpTo<Stage> { inclusive = true }
            launchSingleTop = true
        }
    }
    // what the tabs had (the tab, the search, where the list was) survives the drawer leaving the composition while closed
    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val library: @Composable () -> Unit = { holder.SaveableStateProvider("library") { HomeScreen(
            onOpenSong = { openStage(Stage(songId = it, fromList = true)) },
            onEditSong = { go { nav.navigate(SongEditor(songId = it, fromMenu = true)) } },
            onImport = { query, kind -> go { nav.navigate(Importer(query, kind = kind, fromMenu = true)) } },
            onPlaySetlist = { id, start0, atBreak -> openStage(Stage(setId = id, start = start0, atBreak = atBreak)) },
            onScanSetlist = { go { nav.navigate(ScanSetlist()) } },
            onReceiveCode = { code -> go { nav.navigate(ScanSetlist(code)) } },
            onOpenReceived = { id -> go { nav.navigate(ScanSetlist(inbox = id)) } },
            setlistRequest = request,
            onRequestHandled = { request = null },
            pinned = fixed,
            onPin = if (wide) start::togglePin else null,
            // a group from the menu takes the place of the one open (pinned menu: tapping another group switches the page)
            onOpenSettings = { section, alone, item ->
                go { nav.navigate(Settings(section?.name.orEmpty(), alone, fromMenu = true, item = item.orEmpty())) { popUpTo<Settings> { inclusive = true }; launchSingleTop = true } }
            },
        ) }
    }
    CompositionLocalProvider(LocalDrawer provides drawer, br.app.stagebook.ui.drawer.LocalDrawerGuard provides guard) {
        if (fixed) {
            // on the handle's side (user, 19/11: the menu opening on the other side of the handle was odd)
            Row {
                if (!handleRight) Surface(Modifier.width(PINNED_WIDTH).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) { library() }
                Box(Modifier.weight(1f)) { content() }
                if (handleRight) Surface(Modifier.width(PINNED_WIDTH).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) { library() }
            }
        } else {
            val sheet = (width * DRAWER_SHARE).dp.coerceAtMost(DRAWER_MAX)
            SideMenuDrawer(
                state, right = handleRight,
                // opened by the button only; once open, a drag or a tap outside may close it
                gesturesEnabled = state.isOpen,
                // composed only while it is open or moving: closed, it holds no list, no collectors and no network callbacks
                // (the stage is what runs in a show, and the Fire is the ruler)
                sheet = {
                    Surface(Modifier.width(sheet).fillMaxHeight().imePadding(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        if (state.currentValue != DrawerValue.Closed || state.targetValue != DrawerValue.Closed) library()
                    }
                },
                content = content,
            )
        }
    }
}

/**
 * Opens the menu once when [ask] turns true (back from an update installed with the menu open, user 20/11), then says
 * it is done. Pinned ([fixed]) the menu is already in view beside the stage: nothing to open.
 */
@Composable
internal fun OpenWhenAsked(state: androidx.compose.material3.DrawerState, ask: Boolean, fixed: Boolean, done: () -> Unit) {
    val onDone by androidx.compose.runtime.rememberUpdatedState(done)
    LaunchedEffect(ask) {
        if (!ask) return@LaunchedEffect
        // used up even when another move of the drawer cuts the opening short (audit 20/11: the flag stayed set)
        try { if (!fixed) state.open() } finally { onDone() }
    }
}

/**
 * Where the menu may open and stay pinned: the stage, the empty start, and a Settings page, whose list of groups is the
 * menu itself (user, 19/11: the handle there brings the menu, and a pinned menu stays beside the page). Null: nothing
 * composed yet.
 */
internal fun androidx.navigation.NavDestination?.menuBeside(): Boolean =
    this?.let { it.hasRoute<Stage>() || it.hasRoute<Home>() || it.hasRoute<Settings>() } != false

/**
 * A whole screen (the importer, the receive screen) is never left behind the menu: the menu closes, also when it was
 * still sliding open. A link kept during the show opens as soon as the menu starts to open, and looking only at "already
 * open" let the menu finish opening over the screen it had just called (device test 16/11: nothing seemed to happen).
 */
@Composable
internal fun MenuNotOverScreen(state: androidx.compose.material3.DrawerState, besideStage: Boolean, besideStageNow: () -> Boolean = { besideStage }) {
    val now by androidx.compose.runtime.rememberUpdatedState(besideStageNow)
    // one close at a time, each run to its end: restarted whenever "showing" changed, a close cut itself short as it began
    // (its target is "closed" at once) and the menu was left half way, opening again.
    // [besideStageNow] is asked at the moment the menu shows, of the navigation itself: leaving Settings by its arrow goes
    // back and opens the menu in the same instant, while what was composed still said "a screen is open", and the menu
    // that should come back was closed as it opened (user, 16/11: "back from Options doesn't bring the menu back")
    LaunchedEffect(state, besideStage) {
        androidx.compose.runtime.snapshotFlow { state.currentValue != DrawerValue.Closed || state.targetValue != DrawerValue.Closed }
            .collect { showing -> if (showing && !now()) state.close() }
    }
}

/**
 * The menu sliding in over the screen from the handle's edge: the left, or the right when [right] (user, 19/11: the
 * menu opening on the other side of the handle was odd). Material's drawer only slides from the start edge, so the
 * layout is turned over for the drawer alone, and back again for the menu and the screen inside it.
 */
@Composable
internal fun SideMenuDrawer(
    state: androidx.compose.material3.DrawerState, right: Boolean, gesturesEnabled: Boolean,
    sheet: @Composable () -> Unit, content: @Composable () -> Unit,
) {
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    val flipped = if (right) direction.flip() else direction
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides flipped) {
        ModalNavigationDrawer(
            drawerState = state,
            gesturesEnabled = gesturesEnabled,
            drawerContent = { CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides direction) { sheet() } },
            content = { CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides direction) { content() } },
        )
    }
}

private fun androidx.compose.ui.unit.LayoutDirection.flip() =
    if (this == androidx.compose.ui.unit.LayoutDirection.Ltr) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
