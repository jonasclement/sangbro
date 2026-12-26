package app.sangbro

import android.content.Context

class Preferences(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var receiver: Service
        get() = Service.entries.firstOrNull { it.name == store.getString(RECEIVER, null) } ?: Service.YOUTUBE_MUSIC
        set(value) = store.edit().putString(RECEIVER, value.name).apply()

    var spotifyKeys: SpotifyKeys?
        get() {
            val id = store.getString(SPOTIFY_ID, null) ?: return null
            return SpotifyKeys(id, store.getString(SPOTIFY_SECRET, null) ?: return null)
        }
        set(value) = store.edit()
            .putString(SPOTIFY_ID, value?.clientId)
            .putString(SPOTIFY_SECRET, value?.clientSecret)
            .apply()

    fun createReceiver(service: Service, http: Http, country: String): Receiver = when (service) {
        Service.YOUTUBE_MUSIC -> YouTubeMusic(http, country)
        Service.SPOTIFY -> Spotify(http, country, spotifyKeys)
        Service.APPLE_MUSIC -> AppleMusic(http, country)
    }

    private companion object {
        const val RECEIVER = "receiver"
        const val SPOTIFY_ID = "spotify_client_id"
        const val SPOTIFY_SECRET = "spotify_client_secret"
    }
}

/** Catalogues differ between countries, so searches use the one the phone is set to. */
fun deviceCountry(): String = java.util.Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"
