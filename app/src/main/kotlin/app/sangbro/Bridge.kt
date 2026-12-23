package app.sangbro

import java.io.IOException

sealed interface Outcome {
    /** Ready to open in the receiver: a clear match, or a link that was already for it. */
    data class Open(val url: String) : Outcome

    /** Several could be right, or none; the user picks. */
    data class Choose(
        val source: SourceItem,
        val candidates: List<Candidate>,
        /** Opens the search in the receiver's own app. */
        val searchUrl: String,
        /** The search itself went wrong, as opposed to finding nothing. */
        val searchFailed: Boolean,
    ) : Outcome

    data object Unsupported : Outcome
    data object NotFound : Outcome
    data object NetworkError : Outcome
}

class Bridge(http: Http, country: String, private val receiver: Receiver) {
    private val lookup = SourceLookup(http, YouTubeMusic(http, country))

    /** Blocks on the network. */
    fun translate(text: String): Outcome {
        val url = LinkParser.firstMusicUrl(text) ?: return Outcome.Unsupported
        if (LinkParser.serviceOf(url) == receiver.service) return Outcome.Open(url)
        return try {
            val item = when (val link = LinkParser.parse(url)) {
                null -> return Outcome.Unsupported
                is MusicLink.Item -> link
                is MusicLink.Short -> lookup.expand(link) ?: return Outcome.Unsupported
            }
            val source = runCatching { lookup.lookup(item) }
                .getOrElse { if (it is IOException) throw it else null }
            find(source ?: return Outcome.NotFound)
        } catch (_: IOException) {
            Outcome.NetworkError
        }
    }

    private fun find(source: SourceItem): Outcome {
        val simpler = source.copy(title = Matcher.withoutNoise(source.title))
        val searchUrl = receiver.searchUrl(simpler.query)
        if (!receiver.canSearch) return Outcome.Open(searchUrl)

        var found = emptyList<Scored>()
        var failed = false
        for (query in listOf(source.query, simpler.query).distinct()) {
            val results = try {
                receiver.search(query, source.kind)
            } catch (e: IOException) {
                if (found.isEmpty()) throw e
                break
            } catch (_: Exception) {
                // A changed or rejected API still leaves a search in the receiver's app.
                failed = true
                break
            }
            found = (found + Matcher.rank(source, results))
                .distinctBy { it.candidate.url }.sortedByDescending { it.score }
            val best = found.firstOrNull() ?: continue
            if (best.score >= Matcher.CONFIDENT) return Outcome.Open(best.candidate.url)
        }
        val plausible = found.filter { it.score >= Matcher.PLAUSIBLE }.take(5).map { it.candidate }
        return Outcome.Choose(source, plausible, searchUrl, failed)
    }
}
