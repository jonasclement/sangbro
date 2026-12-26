package app.sangbro

import org.json.JSONObject
import java.net.URLEncoder

/** Searches Apple Music through the public iTunes Search API. */
class AppleMusic(private val http: Http, country: String) : Receiver {
    private val storefront = country.lowercase()
    override val service = Service.APPLE_MUSIC

    override fun search(query: String, kind: Kind): List<Candidate> {
        val entity = when (kind) {
            Kind.TRACK -> "song"
            Kind.ALBUM -> "album"
            Kind.ARTIST -> "musicArtist"
        }
        val response = http.get(
            "https://itunes.apple.com/search?term=${encode(query)}&entity=$entity&limit=20&country=$storefront",
        )
        check(response.status == 200) { "Apple answered ${response.status}" }
        return parse(response.body, kind)
    }

    override fun searchUrl(query: String): String =
        "https://music.apple.com/$storefront/search?term=${encode(query)}"

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")

    companion object {
        private val originParameter = Regex("[?&]uo=\\d+$")

        fun parse(json: String, kind: Kind): List<Candidate> {
            val results = JSONObject(json).getJSONArray("results")
            return (0 until results.length()).mapNotNull { candidate(results.getJSONObject(it), kind) }
        }

        private fun candidate(row: JSONObject, kind: Kind): Candidate? {
            fun text(key: String) = row.optString(key).takeIf { it.isNotEmpty() }
            // "uo" only tells Apple that the link came from this API.
            fun link(key: String) = text(key)?.replace(originParameter, "")
            val artist = text("artistName")
            return when (kind) {
                Kind.TRACK -> {
                    val seconds = row.optInt("trackTimeMillis").takeIf { it > 0 }?.let { (it + 500) / 1000 }
                    Candidate(
                        text("trackName") ?: return null, artist,
                        subtitleOf(artist, text("collectionName"), seconds?.let(::formatDuration)),
                        link("trackViewUrl") ?: return null, seconds,
                    )
                }
                Kind.ALBUM -> Candidate(
                    text("collectionName") ?: return null, artist,
                    subtitleOf(artist, text("releaseDate")?.take(4)),
                    link("collectionViewUrl") ?: return null,
                )
                Kind.ARTIST -> Candidate(
                    artist ?: return null, null, text("primaryGenreName").orEmpty(),
                    link("artistLinkUrl") ?: return null,
                )
            }
        }
    }
}
