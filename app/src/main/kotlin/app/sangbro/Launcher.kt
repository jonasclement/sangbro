package app.sangbro

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object Launcher {
    private const val YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"

    /** Opens the YouTube Music app, or its website if the app is missing. */
    fun openYouTubeMusic(context: Context, url: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, Intent(view).setPackage(YOUTUBE_MUSIC)) || start(context, view)
    }

    /** Targets the browser directly; a plain VIEW intent could come straight back to this app. */
    fun openInBrowser(context: Context, url: String): Boolean = start(
        context,
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            .setData(Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
