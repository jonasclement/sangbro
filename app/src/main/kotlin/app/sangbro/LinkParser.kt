package app.sangbro

import java.net.URI

object LinkParser {
    private val urlInText = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val spotifyId = Regex("[A-Za-z0-9]{22}")
    private val appleId = Regex("(?:id)?([0-9]+)")
    private val countryCode = Regex("[a-z]{2}")
    private val videoId = Regex("[A-Za-z0-9_-]{11}")
    private val albumPlaylistId = Regex("OLAK5uy_[A-Za-z0-9_-]+")
    private val albumBrowseId = Regex("MPREb_[A-Za-z0-9_-]+")
    private val channelId = Regex("UC[A-Za-z0-9_-]{22}")

    fun firstUrl(text: String): String? = urls(text).firstOrNull()

    /** Shared text often has words and other links around it; a link that can be translated is preferred. */
    fun firstMusicUrl(text: String): String? =
        urls(text).firstOrNull { parse(it) != null } ?: urls(text).firstOrNull { serviceOf(it) != null }

    /** The service a link belongs to, also when it is something [parse] does not support, such as a playlist. */
    fun serviceOf(url: String): Service? = webUri(url)?.host?.lowercase()
        ?.let { host -> Service.entries.firstOrNull { host in it.hosts } }

    fun parse(url: String): MusicLink? {
        val uri = webUri(url) ?: return null
        val host = uri.host.lowercase()
        val path = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        return when (serviceOf(url)) {
            Service.SPOTIFY -> when {
                host == "open.spotify.com" -> parseSpotify(path)
                path.isEmpty() -> null
                else -> MusicLink.Short("https://$host${uri.rawPath}")
            }
            Service.APPLE_MUSIC -> parseApple(path, uri.rawQuery)
            Service.YOUTUBE_MUSIC -> parseYouTubeMusic(path, uri.rawQuery)
            null -> null
        }
    }

    private fun webUri(url: String): URI? = runCatching { URI(url) }.getOrNull()
        ?.takeIf { it.scheme?.lowercase() in setOf("http", "https") && it.host != null }

    private fun queryValue(query: String?, name: String): String? =
        query?.split('&')?.firstOrNull { it.startsWith("$name=") }?.removePrefix("$name=")

    private fun urls(text: String): Sequence<String> =
        urlInText.findAll(text).map { it.value.trimEnd('.', ',', ')', ']', '!', '?', ';', ':', '\'') }

    private fun parseSpotify(path: List<String>): MusicLink? {
        val parts = if (path.firstOrNull()?.startsWith("intl-") == true) path.drop(1) else path
        val kind = when (parts.getOrNull(0)) {
            "track" -> Kind.TRACK
            "album" -> Kind.ALBUM
            "artist" -> Kind.ARTIST
            else -> return null
        }
        val id = parts.getOrNull(1)?.takeIf(spotifyId::matches) ?: return null
        return MusicLink.Item(Service.SPOTIFY, kind, id)
    }

    private fun parseApple(path: List<String>, query: String?): MusicLink? {
        val country = path.firstOrNull()?.lowercase()?.takeIf(countryCode::matches)
        val parts = if (country != null) path.drop(1) else path
        val id = parts.drop(1).lastOrNull()?.let(appleId::matchEntire)?.groupValues?.get(1) ?: return null
        // An album link with ?i= points at one song on the album.
        val songId = queryValue(query, "i")?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        return when (parts.first()) {
            "song" -> MusicLink.Item(Service.APPLE_MUSIC, Kind.TRACK, id, country)
            "album" ->
                if (songId != null) MusicLink.Item(Service.APPLE_MUSIC, Kind.TRACK, songId, country)
                else MusicLink.Item(Service.APPLE_MUSIC, Kind.ALBUM, id, country)
            "artist" -> MusicLink.Item(Service.APPLE_MUSIC, Kind.ARTIST, id, country)
            else -> null
        }
    }

    private fun parseYouTubeMusic(path: List<String>, query: String?): MusicLink? {
        fun item(kind: Kind, id: String?, format: Regex) =
            id?.takeIf(format::matches)?.let { MusicLink.Item(Service.YOUTUBE_MUSIC, kind, it) }
        return when (path.firstOrNull()) {
            "watch" -> item(Kind.TRACK, queryValue(query, "v"), videoId)
            // Other playlists are made by users and have no counterpart elsewhere.
            "playlist" -> item(Kind.ALBUM, queryValue(query, "list"), albumPlaylistId)
            "browse" -> item(Kind.ALBUM, path.getOrNull(1), albumBrowseId)
                ?: item(Kind.ARTIST, path.getOrNull(1), channelId)
            "channel" -> item(Kind.ARTIST, path.getOrNull(1), channelId)
            else -> null
        }
    }
}
