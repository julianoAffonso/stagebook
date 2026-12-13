package br.app.stagebook.data

import br.app.stagebook.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** When saving a song without an artist or year, fills them in from MusicBrainz (without blocking the screen). */
@Singleton
class SongMetadata @Inject constructor(
    private val repository: LibraryRepository,
    private val musicBrainz: MusicBrainz,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private companion object { const val LATER_TRIES = 3; const val LATER_PAUSE_MS = 3_000L }

    fun completeLater(songId: String) {
        val song = repository.song(songId) ?: return
        if (song.title.isBlank() || (song.author.isNotBlank() && song.year.isNotBlank())) return
        scope.launch {
            // in the background, nobody waits: it gives way to an import that is waiting for its year, and tries again a little later
            var info: MusicBrainz.Info? = null
            for (attempt in 0 until LATER_TRIES) {
                info = musicBrainz.lookup(song.title, song.author, patient = false)
                if (info != null) break
                kotlinx.coroutines.delay(LATER_PAUSE_MS)
            }
            val found = info ?: return@launch
            repository.updateSong(songId) { cur ->
                cur.copy(author = cur.author.ifBlank { found.artist }, year = cur.year.ifBlank { found.year })
            }
        }
    }
}

/**
 * The tag an imported song gets by the language of its lyrics (user, 13/12): [tag] is National or International, [pair]
 * both names, so a song that already has one of them is left alone. Only with the app in Portuguese, where the two tags
 * and "Split national and international" exist: in any other language there is no tag and nothing is detected.
 */
data class OriginTags(val tag: String, val pair: List<String>) {
    /** [tags] with this one, unless the song already says which it is. */
    fun addTo(tags: List<String>): List<String> =
        if (tags.any { t -> pair.any { it.equals(t, ignoreCase = true) } }) tags else br.app.stagebook.domain.Tags.add(tags, tag)

    companion object {
        fun of(context: android.content.Context, text: String): OriginTags? {
            val shown = Languages.wrap(context)
            val language = shown.resources.configuration.locales[0].language
            if (language != "pt") return null
            val lyrics = br.app.stagebook.domain.LyricsLanguage.detect(text) ?: return null   // too few words, or a tie: no guess
            val national = shown.getString(br.app.stagebook.R.string.tags_national)
            val international = shown.getString(br.app.stagebook.R.string.tags_international)
            return OriginTags(if (lyrics == language) national else international, listOf(national, international))
        }
    }
}

/** Imported lyrics waiting for review in the editor (the navigation route carries only ids, not the lyrics). */
@Singleton
class ImportDraft(private val originTags: (text: String) -> OriginTags?) {
    @Inject constructor(@dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context) : this({ text -> OriginTags.of(context, text) })

    /** No tag by the lyrics' language (the tests that don't care). */
    constructor() : this({ null })

    /** [origin]: the National or International tag the lyrics' language gives it (null: none, see [OriginTags]). */
    data class Draft(val title: String, val artist: String, val year: String, val text: String, val origin: OriginTags? = null)

    private var pending: Draft? = null

    fun put(draft: Draft) { pending = draft.copy(origin = draft.origin ?: originTags(draft.text)) }

    fun take(): Draft? = pending.also { pending = null }
}
