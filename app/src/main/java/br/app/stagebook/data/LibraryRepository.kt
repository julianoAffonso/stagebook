package br.app.stagebook.data

import android.content.Context
import android.util.Log
import br.app.stagebook.data.model.Library
import br.app.stagebook.data.model.Look
import br.app.stagebook.data.model.SectionLang
import br.app.stagebook.data.model.Setlist
import br.app.stagebook.data.model.Song
import br.app.stagebook.di.ApplicationScope
import br.app.stagebook.domain.QrPayload
import br.app.stagebook.domain.SectionGuesser
import br.app.stagebook.domain.SetlistBreaks
import br.app.stagebook.domain.Sections
import br.app.stagebook.domain.SongMatch
import br.app.stagebook.domain.SongSearch
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Library, setlists and look in a JSON inside the app (no account). Every change applies right away in memory and is
 * saved in the background, with an atomic file swap.
 */
@Singleton
class LibraryRepository @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val pickPrefs = context.getSharedPreferences("setlist_pick", Context.MODE_PRIVATE)

    /** The tags last chosen in "Add songs" of this setlist, so the next time it opens with the same filter. */
    fun pickedTags(setId: String): Set<String> = pickPrefs.getStringSet(setId, null).orEmpty().toSet()

    fun setPickedTags(setId: String, tags: Set<String>) {
        pickPrefs.edit().apply { if (tags.isEmpty()) remove(setId) else putStringSet(setId, tags) }.apply()
    }

    private val file = File(context.filesDir, "stagebook.json")
    private val pdfDir = File(context.filesDir, "pdfs")
    private val backup = File(context.filesDir, "stagebook.json.bak")   // the version saved before the current one
    private val _library = MutableStateFlow(Library())
    val library: StateFlow<Library> = _library.asStateFlow()
    /** Song search index, rebuilt only when the songs change (not with color, font or setlist). */
    val songSearch: Flow<SongSearch> = library.map { it.songs }
        // search and list rows only use title, artist and year (and the order): saving zoom or lyrics doesn't rebuild
        // the keys of 200 songs
        .distinctUntilChanged { a, b ->
            a.size == b.size && a.indices.all { a[it].id == b[it].id && a[it].title == b[it].title && a[it].author == b[it].author && a[it].year == b[it].year && a[it].tags == b[it].tags }
        }
        .map(SongSearch::of)
        .flowOn(Dispatchers.Default)
        // a single index for Songs and Pick songs, kept 5 s after the last screen leaves
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    /**
     * Songs that have just lost their audio (a file opened without the tracks, Android's own copy on a new device),
     * for one window that names them; empty once it was seen. Later the editor and the stage still say it per song.
     */
    private val _lostAudio = MutableStateFlow<List<br.app.stagebook.data.model.LostAudio>>(emptyList())
    val lostAudio: StateFlow<List<br.app.stagebook.data.model.LostAudio>> = _lostAudio.asStateFlow()
    fun reportLostAudio(songs: List<Song>) { _lostAudio.value = songs.map { br.app.stagebook.data.model.LostAudio(it.title, it.trackName) } }
    fun lostAudioSeen() { _lostAudio.value = emptyList() }

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val ready = CompletableDeferred<Unit>()
    private val writeLock = Mutex()
    private val writePending = AtomicBoolean(false)

    init {
        scope.launch(Dispatchers.IO) {
            val read = load()
            // a song pointing to a track that isn't here (the songs came with Android's copy, the tracks never do)
            // would look ready and fail on stage: the link goes, the track's name stays
            val tracks = File(context.filesDir, "tracks")
            val clean = read.withoutMissingTracks { File(tracks, it).exists() }.withoutMissingPdfs { File(pdfDir, it).exists() }
            _library.value = clean
            if (clean !== read) {
                val linked = read.songs.filter { it.track.isNotEmpty() }.mapTo(HashSet()) { it.id }
                reportLostAudio(clean.songs.filter { it.audioLost && it.id in linked })
            }
            // ready first: whoever reacts to "loaded" and changes something right away must see the change applied,
            // not queued for later (a read right after a save could see the old library)
            ready.complete(Unit)
            _loaded.value = true
            if (clean !== read && writePending.compareAndSet(false, true)) persist()
        }
    }

    private fun load(): Library {
        if (!file.exists()) return readOrNull(backup) ?: Library()
        return readOrNull(file) ?: run {
            // corrupted file: keeps the original so nothing is lost and opens the previous version
            file.renameTo(File(file.parentFile, "stagebook.corrompido.${System.currentTimeMillis()}.json"))
            readOrNull(backup) ?: Library()
        }
    }

    private fun readOrNull(f: File): Library? =
        if (!f.exists()) null
        else try { f.inputStream().buffered(64 * 1024).use { LibraryCodec.decode(it, ::newId) } } catch (e: Exception) { Log.w(TAG, "couldn't read ${f.name}", e); null }

    /** Changes memory right away (the screen reacts at once) and saves next. Before loading, waits for the file. */
    private fun mutate(change: (Library) -> Library) {
        if (!ready.isCompleted) {
            scope.launch { ready.await(); mutate(change) }
            return
        }
        _library.update(change)
        // several changes in a row (import, standardize) become a single save, with the newest state
        if (writePending.compareAndSet(false, true)) scope.launch { persist() }
    }

    private suspend fun persist() = withContext(Dispatchers.IO + NonCancellable) {
        // a short wait gathers a burst of changes (typing, dragging) into one write
        delay(SAVE_DELAY_MS)
        writeLock.withLock {
            writePending.set(false)
            // a full disk or a write failure can't crash the app on stage: the change stays in memory and the next
            // change tries to save again
            try {
                // atomic swap: powering off midway doesn't corrupt the library
                val lib = _library.value
                file.replaceAtomically(backup) { LibraryCodec.encodeTo(lib, it) }
            } catch (e: IOException) {
                Log.w(TAG, "falha ao gravar a biblioteca", e)
            }
        }
    }

    fun newId(): String = UUID.randomUUID().toString()

    // ---- songs ----
    fun song(id: String): Song? = _library.value.song(id)

    /** The same song already in the library (title + artist; see SongMatch), or null. */
    fun findSong(title: String, artist: String): Song? =
        _library.value.songs.firstOrNull { SongMatch.same(it.title, it.author, title, artist) }

    /** Saves the song (empty id = new) and returns the id. */
    fun saveSong(song: Song): String {
        val id = song.id.ifEmpty { newId() }
        // a PDF name from outside (a band answer, a file) that is not a plain file name is no PDF: it never points out of its folder
        val saved = song.copy(id = id).let { if (it.pdf.isEmpty() || PdfStore.safeName(it.pdf) != null) it else it.copy(pdf = "", pdfName = "", pdfMarks = emptyList(), pdfCrops = emptyList(), pdfHidden = emptyList(), pdfPage = 0, pdfText = false) }
        mutate { lib ->
            val exists = lib.songs.any { it.id == id }
            lib.copy(songs = if (exists) lib.songs.map { if (it.id == id) saved else it } else lib.songs + saved)
        }
        return id
    }

    fun updateSong(id: String, change: (Song) -> Song) =
        mutate { lib -> lib.copy(songs = lib.songs.map { if (it.id == id) change(it) else it }) }

    /** The song was played on show day [day]: counted once a day (a second time that day writes nothing). */
    fun countPlay(id: String, day: String, setlist: String = "") {
        val song = song(id) ?: return
        if (br.app.stagebook.domain.PlayStats.record(song, day) == null) return
        // the count and the history line in one save: the history keeps the name as it is now (user, 22/11)
        mutate { lib ->
            val now = lib.song(id) ?: return@mutate lib
            val counted = br.app.stagebook.domain.PlayStats.record(now, day) ?: return@mutate lib
            lib.copy(
                songs = lib.songs.map { if (it.id == id) counted else it },
                history = br.app.stagebook.domain.PlayHistory.add(lib.history, br.app.stagebook.data.model.PlayEntry(day, now.title, now.author, setlist)),
            )
        }
    }

    /** Changes several songs in one save (tags on a selection). */
    fun updateSongs(ids: Collection<String>, change: (Song) -> Song) {
        val set = ids.toSet()
        mutate { lib -> lib.copy(songs = lib.songs.map { if (it.id in set) change(it) else it }) }
    }

    /**
     * "Split national and international" (vocalist, 01/11): the songs with neither tag yet get one by the lyrics
     * language: in the app's [language] is national, any other known language international (the ones it can't tell
     * stay out). [preview] only counts, for the confirmation. Returns (national, international).
     */
    fun autoTags(national: String, international: String, language: String, preview: Boolean): Pair<Int, Int> {
        if (language !in br.app.stagebook.domain.LyricsLanguage.known) return 0 to 0
        val pending = _library.value.songs
            .filter { !br.app.stagebook.domain.Tags.has(it, national) && !br.app.stagebook.domain.Tags.has(it, international) }
            .mapNotNull { s -> br.app.stagebook.domain.LyricsLanguage.detect(s.text)?.let { s.id to (it == language) } }
        val brazilian = pending.filter { it.second }.map { it.first }.toSet()
        val other = pending.filterNot { it.second }.map { it.first }.toSet()
        if (!preview && pending.isNotEmpty()) {
            mutate { lib ->
                lib.copy(
                    songs = lib.songs.map { s ->
                        when (s.id) {
                            in brazilian -> s.copy(tags = br.app.stagebook.domain.Tags.add(s.tags, national))
                            in other -> s.copy(tags = br.app.stagebook.domain.Tags.add(s.tags, international))
                            else -> s
                        }
                    },
                )
            }
        }
        return brazilian.size to other.size
    }

    /** Deletes several songs (a selection) in one save, and takes them out of the setlists. */
    fun deleteSongs(ids: Collection<String>) {
        val set = ids.toSet()
        // a deleted song's PDF goes with it (the startup sweep catches what a crash left)
        _library.value.songs.filter { it.id in set && it.pdf.isNotEmpty() }.forEach { s -> PdfStore.safeName(s.pdf)?.let { File(pdfDir, it).delete() } }
        mutate { lib -> lib.copy(songs = lib.songs.filterNot { it.id in set }, sets = lib.sets.map { s -> s.withoutSongs(set) }) }
    }

    /** What [deleteSongsKept] took out: the songs with their places, and the setlists that lost songs, before and after. */
    class Deleted internal constructor(internal val songs: List<Pair<Int, Song>>, internal val before: List<Setlist>, internal val after: List<Setlist>)

    /**
     * [deleteSongs] that can be put back ([undoDelete]): the songs' PDFs stay on the disk, where the startup sweep
     * takes them a day later if nothing points to them by then. Null: none of [ids] was here.
     */
    fun deleteSongsKept(ids: Collection<String>): Deleted? {
        val set = ids.toSet()
        val lib = _library.value
        val gone = lib.songs.withIndex().filter { it.value.id in set }.map { it.index to it.value }
        if (gone.isEmpty()) return null
        val before = lib.sets.filter { s -> s.items.any { it in set } }
        mutate { l -> l.copy(songs = l.songs.filterNot { it.id in set }, sets = l.sets.map { s -> s.withoutSongs(set) }) }
        return Deleted(gone, before, before.map { it.withoutSongs(set) })
    }

    /**
     * Puts back what [deleted] took: each song where it was, and into the setlists it left. A setlist changed since
     * then (here, by the band, on the computer) is left as it is now; a song that is here again is not doubled.
     */
    fun undoDelete(deleted: Deleted) = mutate { lib ->
        val here = lib.songs.mapTo(HashSet()) { it.id }
        val songs = lib.songs.toMutableList()
        deleted.songs.filterNot { it.second.id in here }.sortedBy { it.first }.forEach { (at, song) -> songs.add(at.coerceIn(0, songs.size), song) }
        val sets = lib.sets.map { s ->
            val after = deleted.after.firstOrNull { it.id == s.id }
            val before = deleted.before.firstOrNull { it.id == s.id }
            if (before != null && after != null && s.items == after.items && s.breaks == after.breaks) s.copy(items = before.items, breaks = before.breaks) else s
        }
        lib.copy(songs = songs, sets = sets)
    }

    /** Deletes the song and removes it from the setlists. */
    fun deleteSong(id: String) = deleteSongs(listOf(id))

    // ---- setlists ----
    fun createSetlist(name: String, date: String = Setlist.today()): String {
        val id = newId()
        mutate { it.copy(sets = listOf(Setlist(id = id, name = name, date = date)) + it.sets) }
        return id
    }

    /**
     * A copy of the setlist (same songs and breaks, today's day) under [name], first in the list: to build one show from
     * another. Null when the setlist isn't there.
     */
    fun duplicateSetlist(id: String, name: String): String? {
        val from = library.value.setlist(id) ?: return null
        val copy = newId()
        mutate { it.copy(sets = listOf(Setlist(id = copy, name = name, items = from.items, breaks = from.breaks, date = Setlist.today())) + it.sets) }
        return copy
    }

    private fun updateSet(id: String, change: (Setlist) -> Setlist) =
        mutate { lib -> lib.copy(sets = lib.sets.map { if (it.id == id) change(it) else it }) }

    fun renameSetlist(id: String, name: String) = updateSet(id) { it.copy(name = name) }

    /** The setlist's show day ("yyyy-MM-dd", "" = none); anything else that isn't a date is left out. */
    fun setSetlistDate(id: String, date: String) {
        val clean = date.takeIf { it.isEmpty() || runCatching { java.time.LocalDate.parse(it) }.isSuccess } ?: return
        updateSet(id) { it.copy(date = clean) }
    }

    fun deleteSetlist(id: String) {
        setPickedTags(id, emptySet())
        mutate { lib -> lib.copy(sets = lib.sets.filterNot { it.id == id }) }
    }

    /** Several setlists deleted in one save (one each was a write of the whole library per setlist; audit 22/11). */
    fun deleteSetlists(ids: Collection<String>) {
        val gone = ids.toSet()
        gone.forEach { setPickedTags(it, emptySet()) }
        mutate { lib -> lib.copy(sets = lib.sets.filterNot { it.id in gone }) }
    }

    /** Several songs out of a setlist in one save: each as [removeItem] takes it, only if it is still at its place. */
    fun removeItems(setId: String, picks: List<Pair<Int, String>>) = updateSet(setId) { s ->
        val out = picks.filter { (i, songId) -> s.items.getOrNull(i) == songId }.map { it.first }.toSet()
        if (out.isEmpty()) s
        else s.copy(items = s.items.filterIndexed { i, _ -> i !in out }, breaks = SetlistBreaks.afterRemoving(s.breaks, s.items.size, out))
    }

    /** The song at [from] goes to [to] (positions among the songs); the breaks stay between the same songs. */
    fun moveItem(setId: String, from: Int, to: Int) = updateSet(setId) { s ->
        if (from !in s.items.indices || to !in s.items.indices) s
        else s.moved(SetlistBreaks.moveSong(s.items.size, s.breaks, from, to))
    }

    /** A row of the setlist screen (a song or a break) dragged from [from] to [to], counting songs and breaks. */
    fun moveRow(setId: String, from: Int, to: Int) = updateSet(setId) { s -> s.moved(SetlistBreaks.moveRow(s.items.size, s.breaks, from, to)) }

    /** A new break before the last song; the person drags it into place. Nothing with fewer than 2 songs. */
    fun addBreak(setId: String) = updateSet(setId) { s -> s.copy(breaks = SetlistBreaks.add(s.breaks, s.items.size)) }

    /** Takes out the break before the song at [position]. */
    fun removeBreak(setId: String, position: Int) = updateSet(setId) { s -> s.copy(breaks = SetlistBreaks.remove(s.breaks, position)) }

    /**
     * Only removes it if it's still the same song in that place: the 2nd tap of a double tap doesn't take the next one.
     */
    fun removeItem(setId: String, index: Int, songId: String) = updateSet(setId) { s ->
        if (s.items.getOrNull(index) != songId) s
        else s.copy(items = s.items.toMutableList().apply { removeAt(index) }, breaks = SetlistBreaks.afterRemoving(s.breaks, s.items.size, setOf(index)))
    }

    /**
     * Undoes [removeItem]: the song that was at [index] of [before] goes back there. With the setlist as the removal
     * left it, the breaks come back too; changed meanwhile (songs or breaks), the song goes as near as it can and the current breaks stay (shifted).
     */
    fun restoreItem(setId: String, index: Int, before: Setlist) = mutate { lib ->
        val songId = before.items.getOrNull(index)
        if (songId == null || lib.song(songId) == null) return@mutate lib
        lib.copy(sets = lib.sets.map { s ->
            when {
                s.id != setId -> s
                s.items == before.items.filterIndexed { i, _ -> i != index } -> {
                    // the breaks as the removal left them: the old ones come back; moved meanwhile, the current ones shift
                    val left = SetlistBreaks.afterRemoving(before.breaks, before.items.size, setOf(index))
                    val breaks = if (s.breaks == left) before.breaks else s.breaks.map { if (it > index) it + 1 else it }
                    s.copy(items = before.items, breaks = breaks).withValidBreaks()
                }
                songId in s.items -> s
                else -> {
                    val at = index.coerceAtMost(s.items.size)
                    s.copy(items = s.items.toMutableList().apply { add(at, songId) }, breaks = s.breaks.map { if (it > at) it + 1 else it }).withValidBreaks()
                }
            }
        })
    }

    /** They go at the end, in the chosen order; one already in the setlist doesn't go in again. */
    fun addToSetlist(setId: String, songIds: List<String>) = updateSet(setId) { s ->
        // (a song deleted while it waited to go in doesn't go in as an empty row)
        val known = _library.value.songs.mapTo(HashSet()) { it.id }
        s.copy(items = s.items + songIds.filter { it in known && it !in s.items }.distinct()).withValidBreaks()
    }

    /**
     * What the screen that picks a setlist's songs ends in, in one save: the songs unchecked there leave ([remove]: every
     * place they had, the breaks kept between the same songs) and the ones checked go in after the rest, in that order.
     */
    fun changeSetlistSongs(setId: String, remove: Set<String>, add: List<String>) = updateSet(setId) { s ->
        val out = s.items.indices.filterTo(HashSet()) { s.items[it] in remove }
        val kept = if (out.isEmpty()) s else s.copy(items = s.items.filterIndexed { i, _ -> i !in out }, breaks = SetlistBreaks.afterRemoving(s.breaks, s.items.size, out))
        // (a song deleted while it waited to go in doesn't go in as an empty row)
        val known = _library.value.songs.mapTo(HashSet()) { it.id }
        kept.copy(items = kept.items + add.filter { it in known && it !in kept.items }.distinct()).withValidBreaks()
    }

    /**
     * Replaces the setlist's songs (the QR scanned over a setlist with the same name, the editor on the computer). A
     * break stays before the same song when it's still there, unless the caller says where they go ([breaks]: positions
     * in the new list, already placed by the caller; the editor on the computer shows and moves them).
     */
    fun setSetlistItems(setId: String, songIds: List<String>, breaks: List<Int>? = null) = updateSet(setId) { s ->
        val items = songIds.distinct()
        s.copy(items = items, breaks = breaks?.let { SetlistBreaks.normalise(it, items.size) } ?: SetlistBreaks.afterReplacing(s.breaks, s.items, items))
    }

    /**
     * A setlist that came from the band or by the 3 words, with its breaks: [slots] are its songs in the sender's
     * order (null = not here). The sender's [breaks] replace the ones the setlist had, each kept only where this
     * setlist can have one; with nothing said about breaks (null: the QR, an older app) the setlist's own stay, as
     * when its songs are replaced. The one way in for the app's receive screen and the editor on the computer.
     */
    // how many times each setlist was changed by someone other than this screen (the band's, the computer's editor): a setlist half
    // edited here compares it to tell that "Discard" would undo their change too
    private val _external = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Int>>(emptyMap())
    val externalEdits: kotlinx.coroutines.flow.StateFlow<Map<String, Int>> = _external
    /**
     * Where the count starts in this run of the app: a screen that kept a count from a run the system killed finds a different
     * one, and warns (it can't know what changed meanwhile) instead of comparing with a count that started over.
     */
    val externalBase: Int = (System.nanoTime() and 0x3fffffff).toInt()
    // (several threads mark it: the band's, the computer's, the screen's)
    fun markExternalEdit(setId: String) = _external.update { it + (setId to ((it[setId] ?: externalBase) + 1)) }

    /**
     * "Discard" on a setlist: its songs and breaks as they were, written as they were (an old setlist with the same song twice
     * keeps both), but for the songs deleted meanwhile, which don't come back as empty rows.
     */
    fun restoreSetlist(setId: String, songIds: List<String>, breaks: List<Int>) = updateSet(setId) { s ->
        val known = _library.value.songs.mapTo(HashSet()) { it.id }
        val keep = songIds.map { it in known }
        // a break before a song that is gone moves to the next one that stays
        val moved = breaks.map { b -> keep.take(b.coerceIn(0, keep.size)).count { it } }
        val items = songIds.filterIndexed { i, _ -> keep[i] }
        s.copy(items = items, breaks = SetlistBreaks.normalise(moved, items.size))
    }

    fun setReceivedSetlist(setId: String, slots: List<String?>, breaks: List<Int>?) {
        markExternalEdit(setId)
        if (breaks == null) { setSetlistItems(setId, slots.filterNotNull()); return }
        updateSet(setId) { s ->
            val placed = SetlistBreaks.place(slots, breaks)
            s.copy(items = placed.items, breaks = placed.breaks)
        }
    }

    fun qrPayload(setId: String): ByteArray? = _library.value.setlist(setId)?.let { QrPayload.build(it, _library.value) }

    // ---- look ----
    fun updateLook(change: (Look) -> Look) = mutate { it.copy(look = change(it.look)) }

    data class SectionsResult(val changed: Int, val unidentified: Int)

    /**
     * Section titles of every song: existing ones are rewritten in the "[Chorus]" format; lyrics with no title at all
     * get their sections found by repetition. Without repetition, they stay as they are.
     */
    suspend fun normalizeSections(lang: SectionLang): SectionsResult {
        ready.await()
        // heavy (the whole library, finding repetition): off the main thread
        val before = _library.value.songs.associate { it.id to it.text }
        var unidentified = 0
        val updated = withContext(Dispatchers.Default) {
            // existing titles stay as they are (the stage shows them in the app's language); only lyrics with no title
            // at all get sections, found by repetition
            before.mapValues { (_, text) ->
                val hasHeaders = text.lines().any { Sections.detect(it) != null || SECTION_DIRECTIVE.matches(it) }
                if (hasHeaders) text
                else SectionGuesser.guess(text, lang) ?: text.also { if (it.isNotBlank()) unidentified++ }
            }
        }
        // only replaces lyrics that are still the same as when it started: an edit or a sync that arrived midway isn't
        // undone by the previous version's text
        var changed = 0
        mutate { lib ->
            changed = 0
            lib.copy(songs = lib.songs.map { s ->
                val new = updated[s.id]
                if (new != null && new != s.text && before[s.id] == s.text) { changed++; s.copy(text = new) } else s
            })
        }
        return SectionsResult(changed, unidentified)
    }

    // ---- library file ----
    /** What the import would do, without changing anything (to ask before replacing lyrics). */
    suspend fun previewImport(json: String): ImportResult {
        ready.await()
        return _library.value.mergeSongs(songTextOnly(json)) { "" }.second
    }

    // the same filter as the backup and the band: a "song" that isn't song text stays out (a songs file can now come
    // from outside the app, tapped in a chat or a file manager)
    private fun songTextOnly(json: String): List<Song> =
        LibraryCodec.decodeSongs(json).filter { br.app.stagebook.domain.BandContent.songOk(it.title, it.author, it.year, it.text) }

    suspend fun importSongs(json: String): ImportResult {
        ready.await()
        val incoming = songTextOnly(json)
        var result = ImportResult(0, 0)
        mutate { lib -> lib.mergeSongs(incoming, ::newId).also { result = it.second }.first }
        return result
    }

    /**
     * Backup added to what's here: only missing songs come in (the same song, by title and artist, stays as it is here)
     * and setlists with a new name, pointing to the songs here. Returns how many songs and setlists came in.
     */
    suspend fun mergeBackup(songs: List<Song>, sets: List<Setlist>): Pair<Int, Int> {
        ready.await()
        var added = 0
        var addedSets = 0
        mutate { lib ->
            // the lambda can run again if the library changed meanwhile: the counts start over each time
            added = 0
            addedSets = 0
            val all = lib.songs.toMutableList()
            val index = SongMatch.Index(all, { it.title }, { it.author })
            val idOf = HashMap<String, String>()   // id in the backup → id here
            for (s in songs) {
                if (s.title.isBlank()) continue
                val here = index.find(s.title, s.author)
                if (here != null) idOf[s.id] = here.id
                else { val n = s.copy(id = newId()); all += n; index.add(n); idOf[s.id] = n.id; added++ }
            }
            val names = lib.sets.map { it.name.trim().lowercase() }.toSet()
            val newSets = sets.filter { it.name.trim().lowercase() !in names }
                // a song that didn't come in leaves its place: the breaks follow the ones that did
                .map { s ->
                    val gone = s.items.indices.filterTo(HashSet()) { s.items[it] !in idOf }
                    s.copy(id = newId(), items = s.items.mapNotNull(idOf::get), breaks = SetlistBreaks.afterRemoving(s.breaks, s.items.size, gone))
                }
            addedSets = newSets.size
            // at the top, like a new one: the stored order is newest first (the Setlists tab's "Newest")
            lib.copy(songs = all, sets = newSets + lib.sets)
        }
        return added to addedSets
    }

    /** Backup restored: its songs and setlists replace the ones here (the look stays). */
    /** A backup's history of what was played joins this one: each line once, oldest first (user, 22/11). */
    suspend fun joinHistory(history: List<br.app.stagebook.data.model.PlayEntry>) {
        if (history.isEmpty()) return
        ready.await()
        mutate { lib -> lib.copy(history = (lib.history + history).distinct().sortedBy { it.day }.takeLast(br.app.stagebook.domain.PlayHistory.MAX)) }
    }

    suspend fun restore(songs: List<Song>, sets: List<Setlist>) {
        ready.await()
        mutate { lib -> lib.copy(songs = songs, sets = sets.map { it.withValidBreaks() }) }
    }

    private fun Setlist.withoutSongs(ids: Set<String>): Setlist {
        val gone = items.indices.filterTo(HashSet()) { items[it] in ids }
        return if (gone.isEmpty()) this else copy(items = items.filterNot { it in ids }, breaks = SetlistBreaks.afterRemoving(breaks, items.size, gone))
    }

    private fun Setlist.moved(to: SetlistBreaks.Moved): Setlist = copy(items = to.order.map { items[it] }, breaks = to.breaks)

}

private const val TAG = "stagebook"
private const val SAVE_DELAY_MS = 300L

/** ChordPro section (`{start_of_chorus}`, `{soc}`…): the song already has titles. */
private val SECTION_DIRECTIVE = Regex("""^\s*\{\s*(start_of_\w+|so[cvb])\s*(:.*)?\}\s*$""", RegexOption.IGNORE_CASE)
