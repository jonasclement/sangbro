package app.sangbro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiverTest {
    private class FakeHttp(private val answer: (url: String, headers: Map<String, String>, body: String?) -> HttpResponse) : Http {
        override fun get(url: String, headers: Map<String, String>) = answer(url, headers, null)
        override fun post(url: String, contentType: String, body: String, headers: Map<String, String>) =
            answer(url, headers, body)
    }

    private fun ok(body: String) = HttpResponse(200, null, body)
    private val ytmLink = "https://music.youtube.com/watch?v=lYBUbBu4W08"
    private fun next(title: String, byline: String) = ok(
        """{"a":[{"playlistPanelVideoRenderer":{"videoId":"lYBUbBu4W08","title":{"runs":[{"text":"$title"}]},
           "longBylineText":{"runs":[{"text":"$byline"}]},"lengthText":{"runs":[{"text":"3:34"}]}}}]}""",
    )
    private val song = next("Song", "Band • Album • 1987")

    @Test fun youTubeMusicToAppleMusic() {
        val http = FakeHttp { url, _, _ ->
            when {
                "youtubei/v1/next" in url -> song
                url.startsWith("https://itunes.apple.com/search?term=Band+Song&entity=song") && url.endsWith("country=dk") -> ok(
                    """{"results":[{"trackName":"Song","artistName":"Band","trackTimeMillis":214100,"trackViewUrl":"https://music.apple.com/x?i=1&uo=4"}]}""",
                )
                else -> error(url)
            }
        }
        assertEquals(Outcome.Open("https://music.apple.com/x?i=1"), Bridge(http, "DK", AppleMusic(http, "DK")).translate(ytmLink))
    }

    private fun spotifyHttp(searchStatus: Int = 200) = FakeHttp { url, headers, body ->
        when {
            "youtubei/v1/next" in url -> song
            url == "https://accounts.spotify.com/api/token" -> {
                assertEquals("Basic aWQ6c2VjcmV0", headers["Authorization"])
                assertEquals("grant_type=client_credentials", body)
                ok("""{"access_token":"T"}""")
            }
            url == "https://api.spotify.com/v1/search?q=Band%20Song&type=track&market=DK&limit=10" -> {
                assertEquals("Bearer T", headers["Authorization"])
                HttpResponse(searchStatus, null, """{"tracks":{"items":[null,{"name":"Song","artists":[{"name":"Band"}],
                    "album":{"name":"Album"},"duration_ms":214000,"external_urls":{"spotify":"https://open.spotify.com/track/x"}}]}}""")
            }
            else -> error(url)
        }
    }

    @Test fun youTubeMusicToSpotifyWithKeys() {
        val http = spotifyHttp()
        val spotify = Spotify(http, "DK", SpotifyKeys("id", "secret"))
        assertEquals(Outcome.Open("https://open.spotify.com/track/x"), Bridge(http, "DK", spotify).translate(ytmLink))
    }

    @Test fun spotifyWithoutKeysOpensSearch() {
        val http = spotifyHttp()
        assertEquals(
            Outcome.Open("https://open.spotify.com/search/Band%20Song"),
            Bridge(http, "DK", Spotify(http, "DK", null)).translate(ytmLink),
        )
    }

    @Test fun refusedSpotifySearchIsReportedAsFailed() {
        val http = spotifyHttp(searchStatus = 403)
        val outcome = Bridge(http, "DK", Spotify(http, "DK", SpotifyKeys("id", "secret"))).translate(ytmLink)
        assertTrue(outcome is Outcome.Choose && outcome.searchFailed && outcome.candidates.isEmpty())
    }

    @Test fun linksForTheReceiverAreLeftAlone() {
        val http = FakeHttp { url, _, _ -> error("No request expected: $url") }
        val playlist = "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"
        assertEquals(Outcome.Open(playlist), Bridge(http, "DK", Spotify(http, "DK", null)).translate("Hør: $playlist"))
        assertEquals(Outcome.Open(ytmLink), Bridge(http, "DK", YouTubeMusic(http, "DK")).translate(ytmLink))
        assertEquals(Outcome.Unsupported, Bridge(http, "DK", YouTubeMusic(http, "DK")).translate(playlist))
    }

    @Test fun videoTitlesAreSplit() {
        fun parse(title: String, byline: String) =
            YouTubeMusic.parseTrack(next(title, byline).body, "lYBUbBu4W08")
        assertEquals(SourceItem(Kind.TRACK, "Song (Official Video)", "Band"), parse("Band - Song (Official Video)", "BandVEVO • 1B views • 2M likes"))
        assertEquals(SourceItem(Kind.TRACK, "Song", "Band"), parse("Song", "Band • 1B views • 2M likes"))
        assertEquals(SourceItem(Kind.TRACK, "Song - Live", "Band", 214), parse("Song - Live", "Band • Album • 1987"))
        assertEquals("Song", Matcher.withoutNoise("Song (Official Video)"))
    }

    @Test fun youTubeMusicAlbumPage() {
        val http = FakeHttp { url, _, _ ->
            assertEquals("https://music.youtube.com/playlist?list=OLAK5uy_a", url)
            ok("""<meta property="og:title" content="Album"><meta property="og:description" content="EP • Band">""")
        }
        assertEquals(
            SourceItem(Kind.ALBUM, "Album", "Band"),
            SourceLookup(http, YouTubeMusic(http, "DK")).lookup(MusicLink.Item(Service.YOUTUBE_MUSIC, Kind.ALBUM, "OLAK5uy_a")),
        )
    }
}
