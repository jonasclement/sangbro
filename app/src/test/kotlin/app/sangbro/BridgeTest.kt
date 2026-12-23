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
        override fun get(url: String) = pages[url] ?: HttpResponse(404, null, "")
        override fun postJson(url: String, json: String, headers: Map<String, String>) = search
    }

    private val id = "4cOdK2wGLETKBW3PvgPWqT"
    private val spotifyUrl = "https://open.spotify.com/track/$id"
    private val spotifyPage = HttpResponse(
        200, null,
        """<meta property="og:title" content="Rock &amp; Roll"/><meta property="og:description" content="Band · Album · Song · 1987"/>
           <meta name="music:duration" content="214"/><meta name="music:musician_description" content="Band"/>""",
    )
    private val match = Outcome.Match("https://music.youtube.com/watch?v=abcdefghijk")

    @Test fun spotifyTrack() =
        assertEquals(match, Bridge(FakeHttp(mapOf(spotifyUrl to spotifyPage)), "DK").translate(spotifyUrl))

    @Test fun shortLinkIsFollowed() {
        val http = FakeHttp(mapOf(
            "https://spotify.link/x" to HttpResponse(307, "$spotifyUrl?si=1", ""),
            spotifyUrl to spotifyPage,
        ))
        assertEquals(match, Bridge(http, "DK").translate("https://spotify.link/x"))
    }

    @Test fun appleTrackFromApi() {
        val http = FakeHttp(mapOf("https://itunes.apple.com/lookup?id=22&country=dk" to HttpResponse(
            200, null, """{"results":[{"trackName":"Rock & Roll","artistName":"Band","trackTimeMillis":214720}]}""",
        )))
        assertEquals(match, Bridge(http, "DK").translate("https://music.apple.com/dk/album/x/11?i=22"))
    }

    @Test fun appleTrackFallsBackToPage() {
        val http = FakeHttp(mapOf(
            "https://itunes.apple.com/lookup?id=22&country=dk" to HttpResponse(200, null, """{"results":[]}"""),
            "https://music.apple.com/dk/song/22" to HttpResponse(200, null,
                """<meta name="apple:title" content="Rock &amp; Roll"><meta property="og:title" content="Rock &amp; Roll by Band on Apple&nbsp;Music">"""),
        ))
        assertEquals(match, Bridge(http, "DK").translate("https://music.apple.com/dk/song/x/22"))
    }

    @Test fun brokenSearchStillGivesSomethingToSearchFor() {
        for (search in listOf(HttpResponse(400, null, ""), HttpResponse(200, null, "<html>"), HttpResponse(200, null, "{}"))) {
            val outcome = Bridge(FakeHttp(mapOf(spotifyUrl to spotifyPage), search), "DK").translate(spotifyUrl)
            assertTrue(outcome is Outcome.Choose && outcome.candidates.isEmpty() && outcome.source.query == "Band Rock & Roll")
        }
    }

    @Test fun failures() {
        assertEquals(Outcome.Unsupported, Bridge(FakeHttp(emptyMap()), "DK").translate("hej"))
        assertEquals(Outcome.NotFound, Bridge(FakeHttp(emptyMap()), "DK").translate(spotifyUrl))
        val offline = object : Http {
            override fun get(url: String) = throw IOException()
            override fun postJson(url: String, json: String, headers: Map<String, String>) = throw IOException()
        }
        assertEquals(Outcome.NetworkError, Bridge(offline, "DK").translate(spotifyUrl))
    }

    @Test fun connectionLostBeforeSearch() {
        val http = object : Http {
            override fun get(url: String) = spotifyPage
            override fun postJson(url: String, json: String, headers: Map<String, String>) = throw IOException()
        }
        assertEquals(Outcome.NetworkError, Bridge(http, "DK").translate(spotifyUrl))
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
