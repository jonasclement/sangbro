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
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import java.io.IOException
import kotlin.concurrent.thread

/** Lets the user choose where links open, helps with the one-time setup and tries a link. */
class MainActivity : Activity() {
    private lateinit var preferences: Preferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        preferences = Preferences(this)

        setUpReceivers()
        setUpSpotifyKeys()
        findViewById<Button>(R.id.open_settings).setOnClickListener { openLinkSettings(packageName) }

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
        refresh()
    }

    private fun setUpReceivers() {
        val group = findViewById<RadioGroup>(R.id.receivers)
        for (service in Service.entries) {
            val button = RadioButton(this)
            button.id = View.generateViewId()
            // The choice is restored from the preferences, not from the saved view state.
            button.isSaveEnabled = false
            button.minHeight = (48 * resources.displayMetrics.density).toInt()
            button.text = if (isInstalled(service.packageName)) service.displayName
            else getString(R.string.not_installed, service.displayName)
            group.addView(button)
            if (service == preferences.receiver) group.check(button.id)
            button.setOnClickListener {
                preferences.receiver = service
                refresh()
            }
        }
    }

    private fun setUpSpotifyKeys() {
        val id = findViewById<EditText>(R.id.spotify_id)
        val secret = findViewById<EditText>(R.id.spotify_secret)
        val status = findViewById<TextView>(R.id.spotify_status)
        val save = findViewById<Button>(R.id.spotify_save)
        val remove = findViewById<Button>(R.id.spotify_remove)

        fun showSaved() {
            val saved = preferences.spotifyKeys != null
            status.setText(if (saved) R.string.spotify_keys_saved else R.string.spotify_keys_missing)
            remove.visibility = if (saved) View.VISIBLE else View.GONE
        }
        showSaved()

        save.setOnClickListener {
            val keys = SpotifyKeys(id.text.toString().trim(), secret.text.toString().trim())
            if (keys.clientId.isEmpty() || keys.clientSecret.isEmpty()) return@setOnClickListener
            save.isEnabled = false
            status.setText(R.string.spotify_keys_checking)
            thread {
                val error = checkKeys(keys)
                runOnUiThread {
                    save.isEnabled = true
                    if (error != null) {
                        status.setText(error)
                    } else {
                        preferences.spotifyKeys = keys
                        id.text.clear()
                        secret.text.clear()
                        showSaved()
                    }
                }
            }
        }
        remove.setOnClickListener {
            preferences.spotifyKeys = null
            showSaved()
        }
    }

    /** Runs a real search, since Spotify can accept the keys but still refuse searches. */
    private fun checkKeys(keys: SpotifyKeys): Int? = try {
        Spotify(UrlConnectionHttp, deviceCountry(), keys).search("test", Kind.TRACK)
        null
    } catch (_: IOException) {
        R.string.network_error
    } catch (_: Exception) {
        R.string.spotify_keys_rejected
    }

    private fun refresh() {
        val receiver = preferences.receiver
        val sources = Service.entries - receiver
        findViewById<View>(R.id.spotify_keys).visibility =
            if (receiver == Service.SPOTIFY) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.status).text = sources.joinToString("\n") {
            getString(if (isLinkEnabled(it)) R.string.status_on else R.string.status_off, it.displayName)
        }

        val others = findViewById<LinearLayout>(R.id.other_apps)
        others.removeAllViews()
        // An installed app keeps its own links until the user turns that off.
        for (service in sources.filter { isInstalled(it.packageName) }) {
            val button = Button(this)
            button.isAllCaps = false
            button.text = getString(R.string.turn_off_in, service.displayName)
            button.setOnClickListener { openLinkSettings(service.packageName) }
            others.addView(button)
        }
    }

    /** Before Android 12 there is nothing to enable: Android asks which app to use on the first link. */
    private fun isLinkEnabled(service: Service): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val state = getSystemService(DomainVerificationManager::class.java)
            .getDomainVerificationUserState(packageName) ?: return false
        return state.isLinkHandlingAllowed &&
            state.hostToStateMap[service.hosts.first()]
                .let { it != null && it != DomainVerificationUserState.DOMAIN_STATE_NONE }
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
}
