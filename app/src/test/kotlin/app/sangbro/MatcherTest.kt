package app.sangbro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {
    private fun source(title: String, artist: String? = "Queen", seconds: Int? = 200) =
        SourceItem(Kind.TRACK, title, artist, seconds)
    private fun candidate(title: String, artist: String = "Queen", seconds: Int? = 200) =
        Candidate(title, artist, "", title + artist, seconds)

    private fun assertOpens(source: SourceItem, candidate: Candidate) =
        Matcher.score(source, candidate).let { assertTrue("$it", it >= Matcher.CONFIDENT) }
    private fun assertAsks(source: SourceItem, candidate: Candidate) =
        Matcher.score(source, candidate).let { assertTrue("$it", it < Matcher.CONFIDENT) }

    @Test fun sameRecordingWithDifferentLabels() {
        assertOpens(source("Song"), candidate("Song"))
        assertOpens(source("Song - Remastered 2011"), candidate("Song (2011 Remaster)"))
        assertOpens(source("Song (feat. Someone)", "Queen, Someone"), candidate("Song", "Queen & Someone"))
        assertOpens(source("Déjà Vu", "Beyoncé"), candidate("Deja Vu", "Beyonce"))
        assertOpens(source("Don't Stop"), candidate("Don’t Stop"))
        assertOpens(source("Song - Live at Wembley"), candidate("Song (Live at Wembley)"))
        assertOpens(source("Live Forever"), candidate("Live Forever"))
    }

    @Test fun asksWhenItMayBeAnotherRecording() {
        assertAsks(source("Song"), candidate("Song (Live)"))
        assertAsks(source("Song"), candidate("Song (Karaoke Version)"))
        assertAsks(source("Song (Anna Remix)"), candidate("Song (Bob Remix)"))
        assertAsks(source("Song"), candidate("Song", artist = "Coverband"))
        assertAsks(source("Song"), candidate("Song", seconds = 320))
        assertAsks(source("Song"), candidate("Something Else"))
        assertAsks(source("Song"), candidate("Song (Taylor’s Version)"))
        assertAsks(source("Song", artist = null), candidate("Song"))
    }

    @Test fun simplifiesSearchText() {
        assertEquals("Song", Matcher.withoutNoise("Song (2022 Remaster)"))
        assertEquals("Song", Matcher.withoutNoise("Song - Remastered 2011"))
        assertEquals("Song (Live)", Matcher.withoutNoise("Song (Live)"))
        assertEquals("(I Can't Get No) Satisfaction", Matcher.withoutNoise("(I Can't Get No) Satisfaction - Mono Version"))
    }

    @Test fun prefersExactEdition() {
        val album = SourceItem(Kind.ALBUM, "Album", "Queen")
        val ranked = Matcher.rank(album, listOf(candidate("Album (Deluxe Edition)", seconds = null), candidate("Album", seconds = null)))
        assertEquals("Album", ranked.first().candidate.title)
    }
}
