package app.sangbro

import java.net.URI

object LinkParser {
    private val urlInText = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val spotifyId = Regex("[A-Za-z0-9]{22}")
    private val appleId = Regex("(?:id)?([0-9]+)")
    private val countryCode = Regex("[a-z]{2}")
    private val spotifyShortHosts = setOf("spotify.link", "spotify.app.link")
    private val appleHosts = setOf("music.apple.com", "geo.music.apple.com", "itunes.apple.com")

    fun firstUrl(text: String): String? = urls(text).firstOrNull()

    /** Shared text often has words around the link, so every URL in it is tried. */
    fun parseText(text: String): MusicLink? = urls(text).firstNotNullOfOrNull(::parse)

    fun parse(url: String): MusicLink? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        return when (host) {
            "open.spotify.com" -> parseSpotify(path)
            in spotifyShortHosts -> if (path.isEmpty()) null else MusicLink.Short("https://$host${uri.rawPath}")
            in appleHosts -> parseApple(path, uri.rawQuery)
            else -> null
        }
    }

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
        val songId = query?.split('&')?.firstOrNull { it.startsWith("i=") }
            ?.removePrefix("i=")?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        return when (parts.first()) {
            "song" -> MusicLink.Item(Service.APPLE_MUSIC, Kind.TRACK, id, country)
            "album" ->
                if (songId != null) MusicLink.Item(Service.APPLE_MUSIC, Kind.TRACK, songId, country)
                else MusicLink.Item(Service.APPLE_MUSIC, Kind.ALBUM, id, country)
            "artist" -> MusicLink.Item(Service.APPLE_MUSIC, Kind.ARTIST, id, country)
            else -> null
        }
    }
}
