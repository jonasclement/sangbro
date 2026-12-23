package app.sangbro

import java.text.Normalizer
import kotlin.math.abs

/** Scores search results from 0 to 1 against what the original link pointed to. */
object Matcher {
    /** At or above this the result is opened without asking. */
    const val CONFIDENT = 0.85

    /** Below this a result is not worth offering. Same artist and length alone give 0.5. */
    const val PLAUSIBLE = 0.55

    private val group = Regex("""\s*[(\[]([^()\[\]]*)[)\]]""")
    private val dashSuffix = Regex("""\s+[-–—]\s+(.+)$""")
    private val marks = Regex("""\p{M}+""")
    private val separators = Regex("""[^\p{L}\p{N}]+""")
    private val artistSeparator = Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?|\bx\b|\band\b)\s*""", RegexOption.IGNORE_CASE)

    /** The same words describe a different recording. */
    private val versionWords = Regex(
        """\b(live|remix|mix|acoustic|instrumental|karaoke|cover|demo|sped up|slowed|nightcore|reverb|tribute|in the style of|taylor['’]?s version|re-?recorded)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** Extra text that services add differently for the same recording. */
    private val noiseWords = Regex(
        """\b(feat|ft|featuring|with|video|remaster|remastered|mono|stereo|deluxe|edition|expanded|anniversary|version|edit|single|ep|bonus|explicit|official|audio|lyrics?|visuali[sz]er)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun rank(source: SourceItem, candidates: List<Candidate>): List<Scored> =
        candidates.map { Scored(it, score(source, it)) }.sortedByDescending { it.score }

    /** Drops labels such as "(2022 Remaster)", which can derail a search, but keeps "(Live)". */
    fun withoutNoise(title: String): String {
        fun strip(match: MatchResult): String {
            val inner = match.groupValues[1]
            return if (noiseWords.containsMatchIn(inner) && !versionWords.containsMatchIn(inner)) "" else match.value
        }
        return dashSuffix.replace(group.replace(title, ::strip), ::strip).trim().ifEmpty { title }
    }

    fun score(source: SourceItem, candidate: Candidate): Double {
        val wanted = Title(source.title)
        val found = Title(candidate.title)
        val parts = mutableListOf(0.5 to similarity(wanted.base, found.base))
        if (source.artist != null && candidate.artist != null) {
            parts += 0.3 to artistSimilarity(source.artist, candidate.artist)
        }
        if (source.durationSeconds != null && candidate.durationSeconds != null) {
            parts += 0.2 to durationSimilarity(source.durationSeconds, candidate.durationSeconds)
        }
        var score = parts.sumOf { it.first * it.second } / parts.sumOf { it.first }
        // Without an artist, a matching title says little about a song or an album.
        if (source.kind != Kind.ARTIST && source.artist == null) score *= 0.8
        if (!sameVersion(wanted.version, found.version)) score -= 0.35
        // Separates e.g. the original from the deluxe edition when all else is equal.
        if (tokens(source.title) != tokens(candidate.title)) score -= 0.02
        return score.coerceIn(0.0, 1.0)
    }

    private class Title(raw: String) {
        val base: Set<String>
        val version: Set<String>

        init {
            val versionText = StringBuilder()
            fun strip(match: MatchResult): String {
                val inner = match.groupValues[1]
                val isVersion = versionWords.containsMatchIn(inner)
                if (isVersion) versionText.append(' ').append(inner)
                return if (isVersion || noiseWords.containsMatchIn(inner)) "" else match.value
            }
            val stripped = dashSuffix.replace(group.replace(raw, ::strip), ::strip)
            base = tokens(stripped).ifEmpty { tokens(raw) }
            version = tokens(versionText.toString())
        }
    }

    private fun sameVersion(a: Set<String>, b: Set<String>): Boolean =
        if (a.isEmpty() || b.isEmpty()) a.isEmpty() && b.isEmpty() else similarity(a, b) >= 0.6

    private fun artistSimilarity(wanted: String, found: String): Double {
        val foundTokens = tokens(found)
        val main = tokens(wanted.split(artistSeparator).firstOrNull { it.isNotBlank() } ?: wanted)
        // Services disagree on which guests to list, so the main artist is enough.
        if (main.isNotEmpty() && foundTokens.containsAll(main)) return 1.0
        return similarity(tokens(wanted), foundTokens)
    }

    private fun durationSimilarity(a: Int, b: Int): Double {
        val difference = abs(a - b)
        return if (difference <= 3) 1.0 else (1 - (difference - 3) / 10.0).coerceAtLeast(0.0)
    }

    private fun similarity(a: Set<String>, b: Set<String>): Double =
        if (a.isEmpty() || b.isEmpty()) 0.0 else 2.0 * a.intersect(b).size / (a.size + b.size)

    private fun tokens(text: String): Set<String> =
        Normalizer.normalize(text.replace("'", "").replace("’", ""), Normalizer.Form.NFKD)
            .replace(marks, "").lowercase().split(separators).filter { it.isNotEmpty() }.toSet()
}
