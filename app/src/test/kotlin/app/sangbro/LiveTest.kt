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
            "https://music.youtube.com/watch?v=lYBUbBu4W08",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/playlist?list=OLAK5uy_nmDUsWOMoEcz0SsVqUwir0oxu-k1oUyXE",
            "https://music.youtube.com/browse/MPREb_dcYZhAh5urI",
            "https://music.youtube.com/channel/UCwZEU0wAwIyZb4x5G_KJp2w",
        )
        val http = UrlConnectionHttp
        val receivers = listOf(YouTubeMusic(http, "DK"), AppleMusic(http, "DK"), Spotify(http, "DK", null))
        for (link in links) {
            println("LIVE $link")
            println("  source: ${SourceLookup(http, YouTubeMusic(http, "DK")).lookup(LinkParser.parse(link) as MusicLink.Item)}")
            for (receiver in receivers.filter { it.service != LinkParser.serviceOf(link) }) {
                println("  ${receiver.service}: ${Bridge(http, "DK", receiver).translate(link)}")
            }
        }
    }
}
