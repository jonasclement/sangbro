package app.sangbro

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * Receives a link and translates it. Normally the result opens in the app the user has chosen.
 * A link shared from that app itself is instead converted for someone who uses another service.
 */
class BridgeActivity : Activity() {
    private lateinit var progress: View
    private lateinit var message: TextView
    private lateinit var detail: TextView
    private lateinit var options: LinearLayout
    private lateinit var preferences: Preferences
    private lateinit var target: Service
    private var input = ""

    /** The result is passed on to someone else instead of being opened here. */
    private var sharing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bridge)
        preferences = Preferences(this)
        target = preferences.receiver
        progress = findViewById(R.id.progress)
        message = findViewById(R.id.message)
        detail = findViewById(R.id.detail)
        options = findViewById(R.id.options)
        input = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> intent.dataString
        }.orEmpty()

        val url = LinkParser.firstMusicUrl(input)
        sharing = intent.action == Intent.ACTION_SEND && url != null && LinkParser.serviceOf(url) == target
        when {
            !sharing -> translate()
            url != null && LinkParser.parse(url) != null -> chooseService()
            else -> handle(Outcome.Unsupported)
        }
    }

    override fun onStop() {
        super.onStop()
        // Leaving cancels: the other app must not pop up later on top of something else.
        if (!isChangingConfigurations) finish()
    }

    private fun chooseService() {
        show(getString(R.string.share_with))
        for (service in Service.entries - target) {
            val needsKeys = service == Service.SPOTIFY && preferences.spotifyKeys == null
            val label = if (needsKeys) getString(R.string.share_as_search, service.displayName) else service.displayName
            addOption(label) {
                target = service
                translate()
            }
        }
    }

    private fun translate() {
        show(getString(R.string.finding, target.displayName), loading = true)
        val country = deviceCountry()
        val receiver = preferences.createReceiver(target, UrlConnectionHttp, country)
        thread {
            val outcome = Bridge(UrlConnectionHttp, country, receiver).translate(input)
            runOnUiThread { if (!isFinishing && !isDestroyed) handle(outcome) }
        }
    }

    private fun handle(outcome: Outcome) {
        when (outcome) {
            is Outcome.Open -> deliver(outcome.url)
            is Outcome.Choose -> choose(outcome)
            Outcome.Unsupported -> {
                show(getString(R.string.unsupported))
                addOriginalLink()
            }
            Outcome.NotFound -> {
                show(getString(R.string.not_found))
                addOriginalLink()
            }
            Outcome.NetworkError -> {
                show(getString(R.string.network_error))
                addOption(getString(R.string.retry)) { translate() }
                addOriginalLink()
            }
        }
    }

    private fun choose(outcome: Outcome.Choose) {
        val message = when {
            outcome.candidates.isNotEmpty() -> R.string.choose
            outcome.searchFailed -> R.string.search_failed
            else -> R.string.no_results
        }
        show(getString(message, target.displayName))
        detail.text = listOfNotNull(outcome.source.title, outcome.source.artist).joinToString(" – ")
        detail.visibility = View.VISIBLE
        for (candidate in outcome.candidates) {
            addOption("${candidate.title}\n${candidate.subtitle}") { deliver(candidate.url) }
        }
        val search = if (sharing) R.string.share_search else R.string.search_in
        addOption(getString(search, target.displayName)) { deliver(outcome.searchUrl) }
    }

    private fun addOriginalLink() {
        val url = (LinkParser.firstMusicUrl(input) ?: LinkParser.firstUrl(input)) ?: return
        addOption(getString(R.string.open_original)) { finishIf(Launcher.openOriginal(this, url)) }
    }

    private fun deliver(url: String) =
        finishIf(if (sharing) Launcher.share(this, url) else Launcher.openIn(this, target, url))

    private fun finishIf(opened: Boolean) {
        if (opened) finish() else Toast.makeText(this, R.string.nothing_can_open, Toast.LENGTH_LONG).show()
    }

    private fun show(text: String, loading: Boolean = false) {
        message.text = text
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        detail.visibility = View.GONE
        options.removeAllViews()
    }

    private fun addOption(label: String, onClick: () -> Unit) {
        val button = layoutInflater.inflate(R.layout.item_option, options, false) as Button
        button.text = label
        button.setOnClickListener { onClick() }
        options.addView(button)
    }
}
