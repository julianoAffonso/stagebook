package br.app.stagebook.domain

/**
 * When two songs are the same: same title (ignoring accents/case/punctuation and a guest
 * note, see [titleKey]) and same artist. A blank artist on either
 * side counts as "any". That way "It's My Life" by Bon Jovi and by Talk Talk live side by side, and importing again
 * updates instead of duplicating.
 */
object SongMatch {
    fun same(titleA: String, artistA: String, titleB: String, artistB: String): Boolean =
        titleKey(titleA) == titleKey(titleB) && sameArtistKey(TextKey.of(artistA), TextKey.of(artistB))

    /**
     * Finds "the same song" ([same]) among many, fast: grouped by title key once, the artist compared only inside the
     * group. Merging a 1000-song backup into 2000 songs went from ~2 million comparisons to ~3000 lookups (audit 30/10).
     * Same answer as checking the items in order: the first match wins.
     */
    class Index<T>(items: Iterable<T>, private val title: (T) -> String, private val artist: (T) -> String) {
        private val byTitle = HashMap<String, MutableList<Pair<T, String>>>()

        init { items.forEach(::add) }

        fun add(item: T) { byTitle.getOrPut(titleKey(title(item))) { mutableListOf() } += item to TextKey.of(artist(item)) }

        fun find(title: String, artist: String): T? {
            val a = TextKey.of(artist)
            return byTitle[titleKey(title)]?.firstOrNull { sameArtistKey(it.second, a) }?.first
        }
    }

    // "(part. Samuel Rosa)", "[feat. X]", "(ft X)": the guest written inside the title. Not "(com X)" or "(with X)":
    // those are as often part of the name ("Amor (Com Você)"), and two songs of one artist became the same (audit 30/11)
    private val guestInBrackets = Regex("""\s*[(\[]\s*(?:part\.|partic\.|participa..o(?:\s+especial)?(?:\s+de)?|feat\.?|ft\.?|featuring)\s+[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)
    // the same without brackets, at the end: "Song feat. X". The dot is asked for here: "Part 2" is another piece, and
    // "Six Ft Under" is a whole title
    private val guestAtEnd = Regex("""\s+(?:part\.|feat\.|ft\.|featuring)\s+\S.*$""", RegexOption.IGNORE_CASE)

    /**
     * The title's key for "same song": [TextKey.of] without the guest some sites write in the title (user, 30/11: a
     * shared "A Tal Canção Pra Lua" didn't find "A Tal Canção Pra Lua (part. Samuel Rosa)"). Only the guest goes:
     * "(Ao Vivo)" and "(Acústico)" stay, they are other charts. A title that is nothing but the note keeps it.
     */
    fun titleKey(title: String?): String {
        val whole = TextKey.of(title)
        val bare = TextKey.of(title.orEmpty().replace(guestInBrackets, "").replace(guestAtEnd, ""))
        return bare.ifEmpty { whole }
    }

    /** Artists already as keys ([TextKey.of]): for callers comparing many songs without rebuilding the keys. */
    fun sameArtistKey(a: String, b: String): Boolean = a.isEmpty() || b.isEmpty() || a == b || a.contains(b) || b.contains(a)
}
