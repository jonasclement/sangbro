package app.sangbro

import org.json.JSONObject

/** Finds title, artist and duration for a link. */
class SourceLookup(private val http: Http, private val youTubeMusic: YouTubeMusic) {

    fun lookup(item: MusicLink.Item): SourceItem? = when (item.service) {
        Service.SPOTIFY -> spotify(item)
        Service.APPLE_MUSIC -> appleApi(item) ?: applePage(item)
        Service.YOUTUBE_MUSIC -> if (item.kind == Kind.TRACK) youTubeMusic.track(item.id) else youTubePage(item)
    }

    /** Follows a short link until it reaches something [LinkParser] knows. */
    fun expand(short: MusicLink.Short): MusicLink.Item? {
        var url = short.url
        repeat(6) {
            val response = http.get(url)
            val location = response.location
            if (response.status !in 300..399 || location == null) {
                // Some short links answer with a page that redirects through JavaScript.
                return spotifyUrl.findAll(response.body)
                    .firstNotNullOfOrNull { LinkParser.parse(it.value) as? MusicLink.Item }
            }
            url = resolveRedirect(url, location)
            (LinkParser.parse(url) as? MusicLink.Item)?.let { return it }
        }
        return null
    }

    private fun spotify(item: MusicLink.Item): SourceItem? {
        val path = item.kind.name.lowercase()
        val meta = HtmlMeta.parse(http.getFollowing("https://open.spotify.com/$path/${item.id}") ?: return null)
        val title = meta["og:title"]?.takeIf { it.isNotEmpty() } ?: return null
        // "Artist · Album · Song · 1987" for songs, "Artist · Album · 2012 · 18 songs" for albums.
        val describedArtist = meta["og:description"]?.split(" · ")?.takeIf { it.size > 1 }?.first()
        return when (item.kind) {
            Kind.TRACK -> SourceItem(
                Kind.TRACK,
                title,
                meta["music:musician_description"] ?: describedArtist,
                meta["music:duration"]?.toIntOrNull(),
            )
            Kind.ALBUM -> {
                val match = spotifyAlbumTitle.matchEntire(title)
                SourceItem(Kind.ALBUM, match?.groupValues?.get(1) ?: title, describedArtist ?: match?.groupValues?.get(2))
            }
            Kind.ARTIST -> SourceItem(Kind.ARTIST, title, null)
        }
    }

    private fun appleApi(item: MusicLink.Item): SourceItem? {
        val country = item.country ?: "us"
        val body = http.getFollowing("https://itunes.apple.com/lookup?id=${item.id}&country=$country") ?: return null
        val result = runCatching { JSONObject(body).getJSONArray("results").optJSONObject(0) }.getOrNull() ?: return null
        val artist = result.text("artistName")
        return when (item.kind) {
            Kind.TRACK -> result.text("trackName")?.let { title ->
                val millis = result.optInt("trackTimeMillis")
                SourceItem(Kind.TRACK, title, artist, if (millis > 0) (millis + 500) / 1000 else null)
            }
            Kind.ALBUM -> result.text("collectionName")?.let { SourceItem(Kind.ALBUM, it, artist) }
            Kind.ARTIST -> artist?.let { SourceItem(Kind.ARTIST, it, null) }
        }
    }

    /** Songs that can be streamed but not bought are missing from the iTunes API. */
    private fun applePage(item: MusicLink.Item): SourceItem? {
        val path = if (item.kind == Kind.TRACK) "song" else item.kind.name.lowercase()
        val url = "https://music.apple.com/${item.country ?: "us"}/$path/${item.id}"
        val meta = HtmlMeta.parse(http.getFollowing(url) ?: return null)
        val title = meta["apple:title"]?.takeIf { it.isNotEmpty() } ?: return null
        if (item.kind == Kind.ARTIST) return SourceItem(Kind.ARTIST, title, null)
        val artist = meta["og:title"]?.takeIf { it.startsWith(title) }?.removePrefix(title)
            ?.let(appleByArtist::matchEntire)?.groupValues?.get(1)
        return SourceItem(item.kind, title, artist)
    }

    private fun youTubePage(item: MusicLink.Item): SourceItem? {
        val path = when {
            item.kind == Kind.ARTIST -> "channel/${item.id}"
            item.id.startsWith("MPREb_") -> "browse/${item.id}"
            else -> "playlist?list=${item.id}"
        }
        val meta = HtmlMeta.parse(http.getFollowing("https://music.youtube.com/$path") ?: return null)
        val title = meta["og:title"]?.takeIf { it.isNotEmpty() } ?: return null
        // "Album • Artist" for albums, EPs and singles.
        val artist = meta["og:description"]?.split(" • ")?.getOrNull(1)
        return SourceItem(item.kind, title, artist.takeIf { item.kind == Kind.ALBUM })
    }

    private fun JSONObject.text(key: String): String? = optString(key).takeIf { it.isNotEmpty() }

    private companion object {
        val spotifyUrl = Regex("""https://open\.spotify\.com/[A-Za-z0-9/_-]+""")
        val spotifyAlbumTitle = Regex("""(?:Listen to )?(.+) - [^-]+? by (.+) \| Spotify""")
        val appleByArtist = Regex("""\s+by\s+(.+?)\s+on\s+Apple\s+Music""")
    }
}
