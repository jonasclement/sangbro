package app.sangbro

import java.io.IOException

sealed interface Outcome {
    /** One result is clearly right. */
    data class Match(val url: String) : Outcome
    /** Several could be right, or none; the user picks. */
    data class Choose(val source: SourceItem, val candidates: List<Candidate>) : Outcome
    data object Unsupported : Outcome
    data object NotFound : Outcome
    data object NetworkError : Outcome
}

class Bridge(http: Http, country: String) {
    private val lookup = SourceLookup(http)
    private val youTubeMusic = YouTubeMusic(http, country)

    /** Blocks on the network. */
    fun translate(text: String): Outcome {
        return try {
            val item = when (val link = LinkParser.parseText(text)) {
                null -> return Outcome.Unsupported
                is MusicLink.Item -> link
                is MusicLink.Short -> lookup.expand(link) ?: return Outcome.Unsupported
            }
            find(lookup.lookup(item) ?: return Outcome.NotFound)
        } catch (_: IOException) {
            Outcome.NetworkError
        }
    }

    private fun find(source: SourceItem): Outcome {
        // A failed search still leaves enough to open a normal search in YouTube Music.
        val ranked = search(source)
        val best = ranked.firstOrNull()
        return if (best != null && best.score >= Matcher.CONFIDENT) Outcome.Match(best.candidate.url)
        else Outcome.Choose(source, ranked.filter { it.score >= Matcher.PLAUSIBLE }.take(5).map { it.candidate })
    }

    private fun search(source: SourceItem): List<Scored> {
        val simpler = source.copy(title = Matcher.withoutNoise(source.title))
        var found = emptyList<Scored>()
        for (query in listOf(source.query, simpler.query).distinct()) {
            val results = runCatching { youTubeMusic.search(query, source.kind) }
                .getOrElse { if (it is IOException && found.isEmpty()) throw it else emptyList() }
            found = (found + Matcher.rank(source, results))
                .distinctBy { it.candidate.url }.sortedByDescending { it.score }
            if (found.isNotEmpty() && found.first().score >= Matcher.CONFIDENT) break
        }
        return found
    }
}
