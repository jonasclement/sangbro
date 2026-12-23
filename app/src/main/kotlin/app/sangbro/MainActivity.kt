package app.sangbro

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

/** Helps with the one-time setup and lets the user try a link. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.open_settings).setOnClickListener { openLinkSettings(packageName) }
        bindOtherApp(R.id.spotify_settings, SPOTIFY)
        bindOtherApp(R.id.apple_settings, APPLE_MUSIC)

        val link = findViewById<EditText>(R.id.link)
        findViewById<Button>(R.id.try_link).setOnClickListener {
            val text = link.text.toString().trim()
            if (text.isNotEmpty()) {
                startActivity(
                    Intent(this, BridgeActivity::class.java)
                        .setAction(Intent.ACTION_SEND)
                        .putExtra(Intent.EXTRA_TEXT, text),
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        findViewById<TextView>(R.id.status).text = listOf(
            "Spotify" to "open.spotify.com",
            "Apple Music" to "music.apple.com",
        ).joinToString("\n") { (name, host) ->
            getString(if (isLinkEnabled(host)) R.string.status_on else R.string.status_off, name)
        }
    }

    /** Before Android 12 there is nothing to enable: Android asks which app to use on the first link. */
    private fun isLinkEnabled(host: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val state = getSystemService(DomainVerificationManager::class.java)
            .getDomainVerificationUserState(packageName) ?: return false
        return state.isLinkHandlingAllowed &&
            state.hostToStateMap[host].let { it != null && it != DomainVerificationUserState.DOMAIN_STATE_NONE }
    }

    /** An installed app keeps its own links until the user turns that off. */
    private fun bindOtherApp(buttonId: Int, otherPackage: String) {
        val button = findViewById<Button>(buttonId)
        button.visibility = if (isInstalled(otherPackage)) View.VISIBLE else View.GONE
        button.setOnClickListener { openLinkSettings(otherPackage) }
    }

    private fun isInstalled(name: String): Boolean = try {
        packageManager.getPackageInfo(name, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun openLinkSettings(target: String) {
        val uri = Uri.fromParts("package", target, null)
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return startActivity(details)
        try {
            startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, uri))
        } catch (_: ActivityNotFoundException) {
            startActivity(details)
        }
    }

    private companion object {
        const val SPOTIFY = "com.spotify.music"
        const val APPLE_MUSIC = "com.apple.android.music"
    }
}
