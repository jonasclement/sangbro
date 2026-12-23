package app.sangbro

import org.junit.Assume.assumeTrue
import org.junit.Test

/** Runs against the real services: `LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveTest' -i`. Prints for manual review. */
class LiveTest {
    @Test fun realLinks() {
        assumeTrue(System.getenv("LIVE") == "1")
        val links = System.getenv("LINKS")?.split(' ') ?: listOf(
            "https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT",
            "https://open.spotify.com/album/4aawyAB9vmqN3uQ7FjRGTy",
            "https://open.spotify.com/artist/0gxyHStUsqpMadRV0Di1Qt",
            "https://music.apple.com/dk/album/never-gonna-give-you-up/1559523357?i=1559523359",
            "https://music.apple.com/dk/album/x/1624945511",
            "https://music.apple.com/dk/artist/rick-astley/669771",
        )
        for (link in links) {
            val item = LinkParser.parse(link) as MusicLink.Item
            println("LIVE $link\n  source: ${SourceLookup(UrlConnectionHttp).lookup(item)}")
            println("  result: ${Bridge(UrlConnectionHttp, "DK").translate(link)}")
        }
    }
}
