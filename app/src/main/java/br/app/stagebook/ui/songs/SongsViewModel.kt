package br.app.stagebook.ui.songs

import kotlinx.coroutines.flow.update
import br.app.stagebook.data.BandInternet
import br.app.stagebook.data.BandTrust
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.channels.Channel
import br.app.stagebook.data.BandLink
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.asImageBitmap
import br.app.stagebook.domain.ShareCode
import br.app.stagebook.domain.QrEncoder
import br.app.stagebook.ui.share.CloudUi
import br.app.stagebook.data.SetlistCloud
import br.app.stagebook.data.Connectivity
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.app.stagebook.data.LibraryRepository
import br.app.stagebook.data.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import br.app.stagebook.domain.SongGroups

@Immutable
data class SongRowUi(
    val id: String,
    val title: String,
    val subtitle: String,   // the artist
    val tags: List<String> = emptyList(),
    val songKey: String = "",   // the song's key ("" = none written)
    val bpm: Int = 0,           // 0 = none
    val capo: Int = 0,
    val hasTrack: Boolean = false,
    val hasPdf: Boolean = false,   // the song is a PDF (a sheet of paper in its row)
    val plays: Int = 0,            // show days it was played (see PlayStats)
    val ago: br.app.stagebook.domain.PlayAgo? = null,   // how long since the last of them (null: never)
)

/** A letter of the A to Z index and where its first song is in [SongsUiState.songs]. */
@Immutable
data class SongGroupUi(val letter: String, val first: Int)

@Immutable
data class SongsUiState(
    val loading: Boolean = true,
    val songs: List<SongRowUi> = emptyList(),
    val total: Int = 0,
    val tags: List<String> = emptyList(),        // every tag in the library (the filter's options)
    val chosenTags: Set<String> = emptySet(),
    val sets: List<SetPick> = emptyList(),        // setlists to add a selection to
    val query: String = "",                       // the search these rows came from
    val groups: List<SongGroupUi> = emptyList(),  // the A to Z groups of these rows (none: a plain list)
    val show: br.app.stagebook.domain.PlayShow = br.app.stagebook.domain.PlayShow.ALL,
    val order: br.app.stagebook.domain.SongOrder = br.app.stagebook.domain.SongOrder.AZ,
)

@Immutable
data class SetPick(val id: String, val name: String, val count: Int = 0, val date: String = "")   // how many songs and the show's day, as on its card

/** Adding a selection to a setlist: added (how many, where) or over what the setlist's QR holds. */
sealed interface AddResult {
    data class Added(val count: Int, val set: String, val id: String = "") : AddResult   // id: the setlist, to open it
    data object Limit : AddResult
    data object Gone : AddResult   // the setlist was deleted meanwhile (on another screen, or by the band)
}

/** Waits for the person to stop typing before filtering; clearing the search is immediate. */
fun typingDelay(q: String): Long = if (q.isEmpty()) 0L else 150L

/** Artist and year: under the song's name on stage. */
fun Song.subtitle(): String = listOf(author, year).filter { it.isNotBlank() }.joinToString(" · ") { it.trim() }

/** The artist alone: a list's rows leave the year out (user, 13/11). */
fun Song.artistLine(): String = author.trim()

@HiltViewModel
class SongsViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val connectivity: Connectivity,
    private val setlistCloud: SetlistCloud,
    private val bandLink: BandLink,
    private val bandTrust: BandTrust,
    private val bandInternet: BandInternet,
    private val pdfImporter: br.app.stagebook.data.PdfImporter,
    // what was checked comes back when Android ends the app in the background and the person returns (audit 29/11)
    private val saved: androidx.lifecycle.SavedStateHandle = androidx.lifecycle.SavedStateHandle(),
) : ViewModel() {
    // the Share sheet's internet code and band send, shared with the setlist screen
    private val share = br.app.stagebook.ui.share.ShareSender(viewModelScope, repository, connectivity, bandLink, bandTrust, bandInternet)
    val internetOn: StateFlow<Boolean> = share.internetOn
    val cloud: StateFlow<CloudUi?> = share.cloud
    val bandOnline: StateFlow<Int> = share.bandOnline
    /** How many band devices got the last send (0 = nobody got it). */
    val bandResult = share.bandResult

    /** Sends the chosen songs over the internet (no setlist); the code shows in a dialog. */
    /** PDF files chosen to come in as songs (the + menu): each is checked, a song is made of the good ones. */
    /**
     * The PDFs picked come in as songs, and [done] gets the result. In the view model's scope: started in the menu's own,
     * closing the menu half way dropped the PDFs still to come, with no word (audit 22/11).
     */
    fun importPdfs(uris: List<android.net.Uri>, done: (br.app.stagebook.data.PdfImporter.Result) -> Unit) {
        viewModelScope.launch { done(pdfImporter.import(uris)) }
    }

    /** The sizes of the PDFs these songs carry (the internet send checks they fit). */
    fun pdfSizesOf(ids: List<String>): List<Long> = setlistCloud.pdfSizes(ids)

    fun shareSongs(ids: List<String>) { if (ids.isNotEmpty()) share.sendCode("") { setlistCloud.sendSongs(ids) } }

    fun dismissCloud() = share.dismissCloud()

    /** The Share sheet opened or closed: turns the band search on or off. */
    fun bandSearch(on: Boolean) = share.bandSearch(on)

    /** Sends the chosen songs to everyone in the band on the network now. */
    fun sendBand(ids: List<String>, wifiOnly: Boolean = false) = share.sendBand(wifiOnly) { setlistCloud.songsPackage(ids) }

    /** Import needs internet: the button is disabled without it (only watched while the screen is open). */
    val online: StateFlow<Boolean> = connectivity.online.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val localNet: StateFlow<Boolean> = connectivity.localNet.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /**
     * The songs checked in the list, in the order they were checked, and the boxes turned on with none checked yet. Kept
     * here, not in the screen: the list leaves the composition when the menu closes or another tab shows, and what was
     * checked is a setlist half made (user, 29/11: the singer left the screen in a show and lost it all).
     */
    val selection = androidx.compose.runtime.mutableStateOf<List<String>>(saved.get<ArrayList<String>>(KEY_SELECTION).orEmpty())
    val pickMode = androidx.compose.runtime.mutableStateOf(saved.get<Boolean>(KEY_PICK_MODE) == true)

    private val query = MutableStateFlow("")
    private val search = repository.songSearch
    private val chosenTags = MutableStateFlow(emptySet<String>())
    private val show = MutableStateFlow(br.app.stagebook.domain.PlayShow.ALL)
    private val order = MutableStateFlow(br.app.stagebook.domain.SongOrder.AZ)
    /** The show day the "last 30 days" and "2 days ago" count from; a test names another one. */
    internal var today: () -> String = { br.app.stagebook.domain.ShowDay.of(java.time.Instant.now(), java.time.ZoneId.systemDefault()) }
    // read again each time the list shows (the menu opens): past the 5 am turn "today" and the 30 days move on with no
    // library change (audit 20/11). Null: read at the next list
    private val day = MutableStateFlow<String?>(null)
    fun shown() { day.value = today() }

    private data class Filters(val tags: Set<String>, val show: br.app.stagebook.domain.PlayShow, val order: br.app.stagebook.domain.SongOrder, val day: String?)
    private val filters = combine(chosenTags, show, order, day, ::Filters)
    // the setlists for "Add to which setlist?": they change without the songs changing (audit 01/11)
    private val setPicks = repository.library.map { l -> l.sets.map { SetPick(it.id, it.name, it.items.size, it.date) } }.distinctUntilChanged()

    // key, tempo, capo and the index letter of every song, shared with the screen that picks songs for a setlist
    private val facts = RowFactsReader().of(repository.library.map { it.songs })

    @OptIn(FlowPreview::class)
    val uiState: StateFlow<SongsUiState> = combine(repository.loaded, search.combine(facts, ::Pair), query.debounce(::typingDelay), filters, setPicks) { loaded, (s, known), q, f, sets ->
        val all = br.app.stagebook.domain.Tags.all(repository.library.value.songs)
        val kept = br.app.stagebook.domain.Tags.stillUsed(f.tags, all)
        val day = f.day ?: today()
        val byPlays = f.order != br.app.stagebook.domain.SongOrder.AZ
        // the plays as they are now: the search keeps the songs it indexed, and a play only changes the count
        val now = repository.library.value.songs.associateBy { it.id }
        val found = br.app.stagebook.domain.Tags.filter(s.find(q), kept) { it.tags }.map { now[it.id] ?: it }
            .filter { br.app.stagebook.domain.PlayStats.shows(it, f.show, day) }
        val rows = br.app.stagebook.domain.PlayStats.sorted(found, f.order) { it }.map {
            val fact = known[it.id]
            // a song the search already has and the facts don't yet: its row comes bare and is redone right after
            SongRowUi(
                it.id, it.title, it.artistLine(), it.tags, fact?.meta?.key.orEmpty(), fact?.meta?.tempo ?: 0, fact?.meta?.capo ?: 0, fact?.hasTrack == true, it.pdf.isNotEmpty(),
                // "how long ago" shows only in the plays orders: A to Z reads no dates (audit 20/11)
                plays = it.plays, ago = if (byPlays) br.app.stagebook.domain.PlayStats.ago(it.lastPlayed, day) else null,
            ) to (fact?.letter ?: SongGroups.letter(it.title))
        }
        // the letters only in A to Z: by plays the list has no alphabet to jump through
        val grouped = if (!byPlays) SongGroups.group(rows) { it.second } else null
        SongsUiState(
            loading = !loaded,
            songs = grouped?.rows?.map { it.first } ?: rows.map { it.first },
            total = repository.library.value.songs.size,
            tags = all,
            chosenTags = kept,
            sets = sets,
            query = q,
            groups = grouped?.groups?.map { SongGroupUi(it.letter, it.first) }.orEmpty(),
            show = f.show,
            order = f.order,
        )
        // off the main thread: the whole library is filtered, sorted and dated here at each change, and a play counted a
        // minute into a song must not cost the stage a frame on a weak tablet (audit 20/11)
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SongsUiState())

    /** The automatic profile imports lyrics or chords: the importer has to ask which before it opens a site. */
    fun asksKind(): Boolean = repository.library.value.look.autoProfile
    fun onQueryChange(q: String) { query.value = q }

    fun onTagsChange(tags: Set<String>) { chosenTags.value = tags }
    fun onShowChange(value: br.app.stagebook.domain.PlayShow) {
        show.value = value
        order.value = br.app.stagebook.domain.PlayStats.orderFor(value, order.value)   // never played: only A to Z
    }
    fun onOrderChange(value: br.app.stagebook.domain.SongOrder) {
        if (value in br.app.stagebook.domain.PlayStats.ordersFor(show.value)) order.value = value
    }

    /** The tags of each chosen song (also the ones the search hides). */
    fun tagsOf(ids: List<String>): List<List<String>> = ids.mapNotNull { repository.song(it)?.tags }

    /** Adds and takes off tags on the chosen songs. */
    fun setTags(ids: List<String>, add: List<String>, remove: List<String>) =
        repository.updateSongs(ids) { song -> song.copy(tags = br.app.stagebook.domain.Tags.apply(song.tags, add, remove)) }



    // the last songs deleted here, while the message offers "Undo"
    private var deleted: LibraryRepository.Deleted? = null

    fun deleteMany(ids: List<String>) { deleted = repository.deleteSongsKept(ids) }

    /** The songs just deleted come back, to their places and their setlists. */
    fun undoDelete() { deleted?.let(repository::undoDelete); deleted = null }

    init {
        // written only when one of them changes: nothing runs while the list is left alone
        viewModelScope.launch { androidx.compose.runtime.snapshotFlow { selection.value }.collect { saved[KEY_SELECTION] = ArrayList(it) } }
        viewModelScope.launch { androidx.compose.runtime.snapshotFlow { pickMode.value }.collect { saved[KEY_PICK_MODE] = it } }
        // a song deleted elsewhere (the band, the computer) leaves the selection: the count and the numbers stay true.
        // The library is only watched while something is checked: this view model lives as long as the app, and with
        // nothing checked every zoom saved or play counted on stage built a set of all the songs for nothing (audit 29/11)
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            androidx.compose.runtime.snapshotFlow { selection.value.isNotEmpty() }.distinctUntilChanged()
                .flatMapLatest { some -> if (some) repository.library.map { l -> l.songs.mapTo(HashSet()) { it.id } }.distinctUntilChanged() else kotlinx.coroutines.flow.emptyFlow() }
                .collect { known ->
                    if (repository.loaded.value && selection.value.any { it !in known }) selection.value = selection.value.filter { it in known }
                }
        }
    }

    /**
     * Adds the selection to a setlist ([setId]), or to a new one named [newName] (empty = date and time) for the show
     * day [date], as on the Setlists tab. The ones already there stay where they are; it stops before going over what the
     * QR can hold.
     */
    fun addToSetlist(ids: List<String>, setId: String?, newName: String, date: String = br.app.stagebook.data.model.Setlist.today()): AddResult {
        val lib = repository.library.value
        val name = newName.ifBlank { br.app.stagebook.data.model.Setlist.defaultName() }
        val set = (if (setId != null) lib.setlist(setId) ?: return AddResult.Gone else null) ?: br.app.stagebook.data.model.Setlist(name = name)
        val extra = ids.filterNot { it in set.items }
        if (!br.app.stagebook.domain.QrPayload.fits(set, lib, extraIds = extra)) return AddResult.Limit
        val id = setId ?: repository.createSetlist(name, date)
        repository.addToSetlist(id, extra)
        return AddResult.Added(extra.size, set.name, id)
    }

    private companion object {
        const val KEY_SELECTION = "selection"
        const val KEY_PICK_MODE = "pickMode"
    }
}
