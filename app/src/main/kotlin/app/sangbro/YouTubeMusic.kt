package app.sangbro

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Talks to YouTube Music through the same endpoints as its web player.
 * It is not an official API, so callers need a fallback for when it changes.
 */
class YouTubeMusic(private val http: Http, private val country: String) : Receiver {
    override val service = Service.YOUTUBE_MUSIC

    override fun search(query: String, kind: Kind): List<Candidate> =
        parse(call("search", "query" to query, "params" to filters.getValue(kind)), kind)

    override fun searchUrl(query: String): String =
        "https://music.youtube.com/search?q=" + URLEncoder.encode(query, "UTF-8")

    fun track(videoId: String): SourceItem? = parseTrack(call("next", "videoId" to videoId), videoId)

    private fun call(endpoint: String, vararg fields: Pair<String, String>): String {
        val client = JSONObject()
            .put("clientName", "WEB_REMIX")
            // The web player's version is its release date; very old versions get rejected.
            .put("clientVersion", "1.${LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE)}.01.00")
            .put("hl", "en")
            .put("gl", country)
        val request = JSONObject()
            .put("context", JSONObject().put("client", client))
        for ((name, value) in fields) request.put(name, value)
        val response = http.post(
            "https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false",
            "application/json",
            request.toString(),
            mapOf("Origin" to "https://music.youtube.com"),
        )
        if (response.status != 200) error("YouTube Music answered ${response.status}")
        return response.body
    }

    companion object {
        /** Opaque values the web player sends for its Songs, Albums and Artists tabs. */
        private val filters = mapOf(
            Kind.TRACK to "EgWKAQIIAWoKEAkQBRAKEAMQBA==",
            Kind.ALBUM to "EgWKAQIYAWoKEAkQBRAKEAMQBA==",
            Kind.ARTIST to "EgWKAQIgAWoKEAkQBRAKEAMQBA==",
        )
        private val duration = Regex("""(?:(\d+):)?(\d{1,2}):(\d{2})""")
        private val albumPlaylist = Regex("OLAK5uy_[A-Za-z0-9_-]+")

        private val videoTitle = Regex("""(.+?)\s+[-–—]\s+(.+)""")

        fun parseTrack(json: String, videoId: String): SourceItem? {
            val rows = mutableListOf<JSONObject>()
            collect(JSONObject(json), "playlistPanelVideoRenderer", rows)
            val row = rows.firstOrNull { it.optString("videoId") == videoId } ?: return null
            val title = runsText(row.optJSONObject("title")).takeIf { it.isNotEmpty() } ?: return null
            val details = runsText(row.optJSONObject("longBylineText")).split(" • ")
            val artist = details.first().takeIf { it.isNotEmpty() }
            if (details.none { it.endsWith(" views") }) {
                return SourceItem(Kind.TRACK, title, artist, seconds(runsText(row.optJSONObject("lengthText"))))
            }
            // A video: often titled "Artist - Song", uploaded by any channel, and with an intro that skews the length.
            val split = videoTitle.matchEntire(title) ?: return SourceItem(Kind.TRACK, title, artist)
            return SourceItem(Kind.TRACK, split.groupValues[2], split.groupValues[1])
        }

        fun parse(json: String, kind: Kind): List<Candidate> {
            val rows = mutableListOf<JSONObject>()
            collect(JSONObject(json), "musicResponsiveListItemRenderer", rows)
            return rows.mapNotNull { candidate(it, kind) }.distinctBy { it.url }
        }

        private fun candidate(row: JSONObject, kind: Kind): Candidate? {
            val columns = row.optJSONArray("flexColumns") ?: return null
            val title = columnText(columns, 0).takeIf { it.isNotEmpty() } ?: return null
            val subtitle = columnText(columns, 1)
            val details = subtitle.split(" • ")
            val browseId = row.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            return when (kind) {
                Kind.TRACK -> {
                    val videoId = row.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
                    if (videoId.isEmpty()) return null
                    Candidate(
                        title, details.first(), subtitle, "https://music.youtube.com/watch?v=$videoId",
                        details.firstNotNullOfOrNull(::seconds),
                    )
                }
                Kind.ALBUM -> {
                    val playlist = albumPlaylist.find(row.toString())?.value
                    val url = when {
                        playlist != null -> "https://music.youtube.com/playlist?list=$playlist"
                        browseId.isNotEmpty() -> "https://music.youtube.com/browse/$browseId"
                        else -> return null
                    }
                    // "Album • Artist • 1987"
                    Candidate(title, details.getOrNull(1), subtitle, url)
                }
                Kind.ARTIST -> {
                    if (browseId.isEmpty()) return null
                    Candidate(title, null, subtitle, "https://music.youtube.com/channel/$browseId")
                }
            }
        }

        private fun columnText(columns: JSONArray, index: Int): String {
            val column = columns.optJSONObject(index)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            return runsText(column?.optJSONObject("text"))
        }

        private fun runsText(text: JSONObject?): String {
            val runs = text?.optJSONArray("runs") ?: return ""
            return (0 until runs.length()).joinToString("") { runs.getJSONObject(it).optString("text") }
        }

        private fun seconds(text: String): Int? {
            val (hours, minutes, seconds) = duration.matchEntire(text.trim())?.destructured ?: return null
            return (hours.toIntOrNull() ?: 0) * 3600 + minutes.toInt() * 60 + seconds.toInt()
        }

        private fun collect(node: Any?, key: String, into: MutableList<JSONObject>) {
            when (node) {
                is JSONObject -> for (name in node.keys()) {
                    val value = node.opt(name)
                    if (name == key && value is JSONObject) into += value else collect(value, key, into)
                }
                is JSONArray -> for (i in 0 until node.length()) collect(node.opt(i), key, into)
            }
        }
    }
}
