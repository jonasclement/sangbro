package app.sangbro

enum class Kind { TRACK, ALBUM, ARTIST }

enum class Service { SPOTIFY, APPLE_MUSIC }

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

data class Candidate(
    val title: String,
    val artist: String?,
    val subtitle: String,
    val url: String,
    val durationSeconds: Int? = null,
)

data class Scored(val candidate: Candidate, val score: Double)
