package app.sangbro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkParserTest {
    private val id = "4cOdK2wGLETKBW3PvgPWqT"
    private fun spotify(kind: Kind) = MusicLink.Item(Service.SPOTIFY, kind, id)
    private fun apple(kind: Kind, id: String, country: String? = "dk") =
        MusicLink.Item(Service.APPLE_MUSIC, kind, id, country)

    @Test fun spotifyLinks() {
        assertEquals(spotify(Kind.TRACK), LinkParser.parse("https://open.spotify.com/track/$id?si=abc"))
        assertEquals(spotify(Kind.TRACK), LinkParser.parse("https://open.spotify.com/intl-da/track/$id"))
        assertEquals(spotify(Kind.ALBUM), LinkParser.parse("http://open.spotify.com/album/$id"))
        assertEquals(spotify(Kind.ARTIST), LinkParser.parse("https://open.spotify.com/artist/$id"))
        assertEquals(MusicLink.Short("https://spotify.link/AbC"), LinkParser.parse("https://spotify.link/AbC"))
    }

    @Test fun appleLinks() {
        assertEquals(apple(Kind.TRACK, "22"), LinkParser.parse("https://music.apple.com/dk/album/navn/11?i=22&uo=4"))
        assertEquals(apple(Kind.ALBUM, "11"), LinkParser.parse("https://music.apple.com/dk/album/navn/11"))
        assertEquals(apple(Kind.TRACK, "22"), LinkParser.parse("https://music.apple.com/dk/song/navn/22"))
        assertEquals(apple(Kind.TRACK, "22"), LinkParser.parse("https://music.apple.com/dk/song/22"))
        assertEquals(apple(Kind.ARTIST, "33"), LinkParser.parse("https://itunes.apple.com/dk/artist/navn/id33"))
        assertEquals(apple(Kind.ALBUM, "11", null), LinkParser.parse("https://music.apple.com/album/11"))
    }

    @Test fun youTubeMusicLinks() {
        fun item(kind: Kind, id: String) = MusicLink.Item(Service.YOUTUBE_MUSIC, kind, id)
        val channel = "UCwZEU0wAwIyZb4x5G_KJp2w"
        assertEquals(item(Kind.TRACK, "lYBUbBu4W08"), LinkParser.parse("https://music.youtube.com/watch?v=lYBUbBu4W08&si=x"))
        assertEquals(item(Kind.TRACK, "lYBUbBu4W08"), LinkParser.parse("https://music.youtube.com/watch?list=RDx&v=lYBUbBu4W08"))
        assertEquals(item(Kind.ALBUM, "OLAK5uy_abc"), LinkParser.parse("https://music.youtube.com/playlist?list=OLAK5uy_abc"))
        assertEquals(item(Kind.ALBUM, "MPREb_abc"), LinkParser.parse("https://music.youtube.com/browse/MPREb_abc"))
        assertEquals(item(Kind.ARTIST, channel), LinkParser.parse("https://music.youtube.com/channel/$channel"))
        assertNull(LinkParser.parse("https://music.youtube.com/playlist?list=PLabc"))
        assertEquals(Service.YOUTUBE_MUSIC, LinkParser.serviceOf("https://music.youtube.com/playlist?list=PLabc"))
    }

    @Test fun rejectsEverythingElse() {
        assertNull(LinkParser.parse("https://open.spotify.com/playlist/$id"))
        assertNull(LinkParser.parse("https://open.spotify.com.evil.example/track/$id"))
        assertNull(LinkParser.parse("https://open.spotify.com/track/../../x"))
        assertNull(LinkParser.parse("https://music.apple.com/dk/playlist/x/pl.123"))
        assertNull(LinkParser.parse("https://music.apple.com/dk"))
        assertNull(LinkParser.parse("ikke et link"))
    }

    @Test fun findsLinkInSharedText() {
        assertEquals("https://open.spotify.com/track/$id", LinkParser.firstMusicUrl("Hør den her (https://open.spotify.com/track/$id)!"))
        assertEquals("https://open.spotify.com/track/$id", LinkParser.firstMusicUrl("https://example.com og https://open.spotify.com/track/$id"))
    }
}
