package app.sangbro

enum class Kind { TRACK, ALBUM, ARTIST }

/** A streaming service. Each one can be where a link comes from and where it should open. */
enum class Service(val displayName: String, val packageName: String, val hosts: Set<String>) {
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music", setOf("music.youtube.com")),
    SPOTIFY("Spotify", "com.spotify.music", setOf("open.spotify.com", "spotify.link", "spotify.app.link")),
    APPLE_MUSIC(
        "Apple Music", "com.apple.android.music",
        setOf("music.apple.com", "geo.music.apple.com", "itunes.apple.com"),
    ),
}

/** A link that has been recognised, but not looked up yet. */
sealed interface MusicLink {
    data class Item(
        val service: Service,
        val kind: Kind,
        val id: String,
        /** Apple Music storefront. The catalogue differs between countries. */
        val country: String? = null,
    ) : MusicLink

    /** A short link that has to be followed to find out what it points to. */
    data class Short(val url: String) : MusicLink
}

/** What the original service says the link is. For artists, [title] is the artist's name. */
data class SourceItem(
    val kind: Kind,
    val title: String,
    val artist: String?,
    val durationSeconds: Int? = null,
) {
    val query: String get() = listOfNotNull(artist, title).joinToString(" ")
}

/** Joins the parts of a result the way they are shown in the list, skipping missing ones. */
fun subtitleOf(vararg parts: String?): String = parts.filterNot { it.isNullOrEmpty() }.joinToString(" • ")

fun formatDuration(seconds: Int): String = "%d:%02d".format(java.util.Locale.ROOT, seconds / 60, seconds % 60)

data class Candidate(
    val title: String,
    val artist: String?,
    val subtitle: String,
    val url: String,
    val durationSeconds: Int? = null,
)

data class Scored(val candidate: Candidate, val score: Double)
