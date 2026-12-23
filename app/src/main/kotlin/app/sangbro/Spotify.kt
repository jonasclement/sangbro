package app.sangbro

import org.json.JSONObject
import java.net.URLEncoder
import java.util.Base64

data class SpotifyKeys(val clientId: String, val clientSecret: String)

/**
 * Searches Spotify through its Web API, which only answers registered apps.
 * Without the user's own keys, links end in a search inside the Spotify app instead.
 */
class Spotify(private val http: Http, private val country: String, private val keys: SpotifyKeys?) : Receiver {
    override val service = Service.SPOTIFY
    override val canSearch get() = keys != null

    override fun search(query: String, kind: Kind): List<Candidate> {
        val type = kind.name.lowercase()
        val response = http.get(
            // 10 is the highest limit Spotify allows for personal apps.
            "https://api.spotify.com/v1/search?q=${encode(query)}&type=$type&market=$country&limit=10",
            mapOf("Authorization" to "Bearer ${token()}"),
        )
        check(response.status == 200) { "Spotify answered ${response.status}" }
        return parse(response.body, kind)
    }

    override fun searchUrl(query: String): String = "https://open.spotify.com/search/${encode(query)}"

    private fun token(): String {
        val (id, secret) = checkNotNull(keys)
        val basic = Base64.getEncoder().encodeToString("$id:$secret".toByteArray())
        val response = http.post(
            "https://accounts.spotify.com/api/token",
            "application/x-www-form-urlencoded",
            "grant_type=client_credentials",
            mapOf("Authorization" to "Basic $basic"),
        )
        check(response.status == 200) { "Spotify rejected the keys (${response.status})" }
        return JSONObject(response.body).getString("access_token")
    }

    /** The query is part of a path in [searchUrl], where a plus sign is not a space. */
    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    companion object {
        fun parse(json: String, kind: Kind): List<Candidate> {
            val items = JSONObject(json).getJSONObject("${kind.name.lowercase()}s").getJSONArray("items")
            return (0 until items.length()).mapNotNull { index ->
                items.optJSONObject(index)?.let { candidate(it, kind) }
            }
        }

        private fun candidate(item: JSONObject, kind: Kind): Candidate? {
            val name = item.optString("name").takeIf { it.isNotEmpty() } ?: return null
            val url = item.optJSONObject("external_urls")?.optString("spotify")?.takeIf { it.isNotEmpty() } ?: return null
            if (kind == Kind.ARTIST) return Candidate(name, null, "", url)
            val artists = item.optJSONArray("artists")
            val artist = (0 until (artists?.length() ?: 0))
                .joinToString(", ") { artists!!.getJSONObject(it).optString("name") }
                .takeIf { it.isNotEmpty() }
            if (kind == Kind.ALBUM) {
                return Candidate(name, artist, subtitleOf(artist, item.optString("release_date").take(4)), url)
            }
            val seconds = item.optInt("duration_ms").takeIf { it > 0 }?.let { (it + 500) / 1000 }
            val album = item.optJSONObject("album")?.optString("name")
            return Candidate(name, artist, subtitleOf(artist, album, seconds?.let(::formatDuration)), url, seconds)
        }
    }
}
