package app.sangbro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BridgeTest {
    private class FakeHttp(
        private val pages: Map<String, HttpResponse>,
        private val search: HttpResponse = HttpResponse(200, null, SEARCH),
    ) : Http {
        override fun get(url: String, headers: Map<String, String>) = pages[url] ?: HttpResponse(404, null, "")
        override fun post(url: String, contentType: String, body: String, headers: Map<String, String>) = search
    }

    private fun bridge(http: Http) = Bridge(http, "DK", YouTubeMusic(http, "DK"))

    private val id = "4cOdK2wGLETKBW3PvgPWqT"
    private val spotifyUrl = "https://open.spotify.com/track/$id"
    private val spotifyPage = HttpResponse(
        200, null,
        """<meta property="og:title" content="Rock &amp; Roll"/><meta property="og:description" content="Band · Album · Song · 1987"/>
           <meta name="music:duration" content="214"/><meta name="music:musician_description" content="Band"/>""",
    )
    private val match = Outcome.Open("https://music.youtube.com/watch?v=abcdefghijk")

    @Test fun spotifyTrack() =
        assertEquals(match, bridge(FakeHttp(mapOf(spotifyUrl to spotifyPage))).translate(spotifyUrl))

    @Test fun shortLinkIsFollowed() {
        val http = FakeHttp(mapOf(
            "https://spotify.link/x" to HttpResponse(307, "$spotifyUrl?si=1", ""),
            spotifyUrl to spotifyPage,
        ))
        assertEquals(match, bridge(http).translate("https://spotify.link/x"))
    }

    @Test fun appleTrackFromApi() {
        val http = FakeHttp(mapOf("https://itunes.apple.com/lookup?id=22&country=dk" to HttpResponse(
            200, null, """{"results":[{"trackName":"Rock & Roll","artistName":"Band","trackTimeMillis":214720}]}""",
        )))
        assertEquals(match, bridge(http).translate("https://music.apple.com/dk/album/x/11?i=22"))
    }

    @Test fun appleTrackFallsBackToPage() {
        val http = FakeHttp(mapOf(
            "https://itunes.apple.com/lookup?id=22&country=dk" to HttpResponse(200, null, """{"results":[]}"""),
            "https://music.apple.com/dk/song/22" to HttpResponse(200, null,
                """<meta name="apple:title" content="Rock &amp; Roll"><meta property="og:title" content="Rock &amp; Roll by Band on Apple&nbsp;Music">"""),
        ))
        assertEquals(match, bridge(http).translate("https://music.apple.com/dk/song/x/22"))
    }

    @Test fun brokenSearchStillGivesSomethingToSearchFor() {
        for (search in listOf(HttpResponse(400, null, ""), HttpResponse(200, null, "<html>"), HttpResponse(200, null, "{}"))) {
            val outcome = bridge(FakeHttp(mapOf(spotifyUrl to spotifyPage), search)).translate(spotifyUrl)
            assertTrue(outcome is Outcome.Choose && outcome.candidates.isEmpty() && outcome.searchUrl.endsWith("?q=Band+Rock+%26+Roll"))
        }
    }

    @Test fun failures() {
        assertEquals(Outcome.Unsupported, bridge(FakeHttp(emptyMap())).translate("hej"))
        assertEquals(Outcome.NotFound, bridge(FakeHttp(emptyMap())).translate(spotifyUrl))
        val offline = object : Http {
            override fun get(url: String, headers: Map<String, String>) = throw IOException()
            override fun post(url: String, contentType: String, body: String, headers: Map<String, String>) = throw IOException()
        }
        assertEquals(Outcome.NetworkError, bridge(offline).translate(spotifyUrl))
    }

    @Test fun connectionLostBeforeSearch() {
        val http = object : Http {
            override fun get(url: String, headers: Map<String, String>) = spotifyPage
            override fun post(url: String, contentType: String, body: String, headers: Map<String, String>) = throw IOException()
        }
        assertEquals(Outcome.NetworkError, bridge(http).translate(spotifyUrl))
    }

    private companion object {
        const val SEARCH = """{"contents":[{"musicResponsiveListItemRenderer":{
            "playlistItemData":{"videoId":"abcdefghijk"},
            "flexColumns":[
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Rock & Roll"}]}}},
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Band"},{"text":" • "},{"text":"Album"},{"text":" • "},{"text":"3:34"}]}}}
            ]}}]}"""
    }
}
