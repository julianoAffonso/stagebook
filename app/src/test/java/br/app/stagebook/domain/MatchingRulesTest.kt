package br.app.stagebook.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Small rules behind "same song" and the tag filter: title similarity, artist keys and tags still in use. */
class MatchingRulesTest {
    @Test fun `similarity is 1 for equal titles and 0 against an empty one`() {
        assertEquals(1.0, SetlistMatcher.similarity("hazard", "hazard"), 0.0)
        assertEquals(1.0, SetlistMatcher.similarity("", ""), 0.0)
        assertEquals(0.0, SetlistMatcher.similarity("hazard", ""), 0.0)
        assertEquals(0.0, SetlistMatcher.similarity("", "hazard"), 0.0)
    }

    @Test fun `similarity drops by one edit over the longer title`() {
        assertEquals(1 - 1.0 / 6, SetlistMatcher.similarity("hazard", "hazrd"), 1e-9)   // missing letter
        assertEquals(1 - 1.0 / 6, SetlistMatcher.similarity("hazard", "hazxrd"), 1e-9)   // wrong letter
        assertEquals(1 - 2.0 / 6, SetlistMatcher.similarity("hazard", "hzaard"), 1e-9)   // two letters swapped
        assertEquals(0.0, SetlistMatcher.similarity("abc", "xyz"), 1e-9)
    }

    @Test fun `similarity is symmetric`() {
        listOf("imagine" to "imagin", "yesterday" to "yesterdays", "a" to "abc").forEach { (a, b) ->
            assertEquals(SetlistMatcher.similarity(a, b), SetlistMatcher.similarity(b, a), 1e-9)
        }
    }

    @Test fun `an unknown artist matches any, and a shorter name inside the full one matches`() {
        assertTrue(SongMatch.sameArtistKey("", "bon jovi"))
        assertTrue(SongMatch.sameArtistKey("bon jovi", ""))
        assertTrue(SongMatch.sameArtistKey("bon jovi", "jon bon jovi"))
        assertFalse(SongMatch.sameArtistKey("bon jovi", "talk talk"))
    }

    @Test fun `a guest written in the title doesn't make another song`() {
        // the pair of 30/11: the singer's shared setlist didn't find the song the band leader already had
        assertTrue(SongMatch.same("A Tal Canção Pra Lua", "Vitor Kley e Samuel Rosa", "A Tal Canção Pra Lua (part. Samuel Rosa)", "Vitor Kley"))
        listOf("Song (feat. Someone)", "Song [ft. Someone]", "Song (ft Someone)", "Song (Featuring Someone)",
            "Song (Participação Especial de Alguém)", "Song feat. Someone", "Song ft. Someone", "Song part. Alguém").forEach {
            assertEquals(it, "song", SongMatch.titleKey(it))
        }
    }

    @Test fun `versions, parts and subtitles stay in the title`() {
        assertEquals("song ao vivo", SongMatch.titleKey("Song (Ao Vivo)"))
        assertEquals("song acustico", SongMatch.titleKey("Song (Acústico)"))
        assertEquals("song part 2", SongMatch.titleKey("Song (Part 2)"))
        assertEquals("song part 2", SongMatch.titleKey("Song Part 2"))
        assertEquals("disco voador s o s", SongMatch.titleKey("Disco Voador (S.O.S)"))
        assertEquals("comfortably numb", SongMatch.titleKey("Comfortably Numb"))   // "com" only counts inside brackets
        assertEquals("feat someone", SongMatch.titleKey("(feat. Someone)"))   // nothing but the note: kept
        // only what can't be anything but a guest goes (audit 30/11): outside brackets the dot is asked for, and "com"
        // and "with" in brackets are as often part of the name
        assertEquals("six ft under", SongMatch.titleKey("Six Ft Under"))
        assertEquals("a feat of strength", SongMatch.titleKey("A Feat of Strength"))
        assertEquals("amor com voce", SongMatch.titleKey("Amor (Com Você)"))
        assertEquals("closer with you", SongMatch.titleKey("Closer (With You)"))
    }

    @Test fun `the library index and the setlist matcher find the song without the guest`() {
        val mine = br.app.stagebook.data.model.Song(id = "1", title = "A Tal Canção Pra Lua", author = "Vitor Kley e Samuel Rosa")
        val index = SongMatch.Index(listOf(mine), { it.title }, { it.author })
        assertEquals(mine, index.find("A Tal Canção Pra Lua (part. Samuel Rosa)", "Vitor Kley"))
        val entry = QrPayload.Entry("A Tal Canção Pra Lua (part. Samuel Rosa)", "Vitor Kley")
        assertEquals(mine, SetlistMatcher.matchExact(entry, listOf(mine)))
        assertEquals(QrMatch.Found(mine), SetlistMatcher.match(entry, listOf(mine)))
    }

    @Test fun `artists are compared without case or accents`() {
        assertTrue(SetlistMatcher.sameArtist("Djavan", "DJAVAN"))
        assertTrue(SetlistMatcher.sameArtist("Caetano Veloso", "caetano"))
        assertTrue(SetlistMatcher.sameArtist("Legião Urbana", "legiao urbana"))
        assertFalse(SetlistMatcher.sameArtist("Bon Jovi", "Talk Talk"))
    }

    @Test fun `a chosen tag no song has any more leaves the filter, ignoring case`() {
        val all = listOf("Rock", "MPB")
        assertEquals(setOf("rock", "MPB"), Tags.stillUsed(setOf("rock", "MPB", "Samba"), all))
        assertEquals(emptySet<String>(), Tags.stillUsed(setOf("Samba"), all))
        assertEquals(emptySet<String>(), Tags.stillUsed(setOf("Rock"), emptyList()))
    }
}
