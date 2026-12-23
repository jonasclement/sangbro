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

/** Receives a link, translates it and hands over to the app the user has chosen. */
class BridgeActivity : Activity() {
    private lateinit var progress: View
    private lateinit var message: TextView
    private lateinit var detail: TextView
    private lateinit var options: LinearLayout
    private lateinit var preferences: Preferences
    private lateinit var target: Service
    private var input = ""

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
        translate()
    }

    override fun onStop() {
        super.onStop()
        // Leaving cancels: the other app must not pop up later on top of something else.
        if (!isChangingConfigurations) finish()
    }

    private fun translate() {
        show(getString(R.string.finding, target.displayName), loading = true)
        val country = deviceCountry()
        val receiver = preferences.createReceiver(UrlConnectionHttp, country)
        thread {
            val outcome = Bridge(UrlConnectionHttp, country, receiver).translate(input)
            runOnUiThread { if (!isFinishing && !isDestroyed) handle(outcome) }
        }
    }

    private fun handle(outcome: Outcome) {
        when (outcome) {
            is Outcome.Open -> open(outcome.url)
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
            addOption("${candidate.title}\n${candidate.subtitle}") { open(candidate.url) }
        }
        addOption(getString(R.string.search_in, target.displayName)) { open(outcome.searchUrl) }
    }

    private fun addOriginalLink() {
        val url = (LinkParser.firstMusicUrl(input) ?: LinkParser.firstUrl(input)) ?: return
        addOption(getString(R.string.open_original)) { finishIf(Launcher.openOriginal(this, url)) }
    }

    private fun open(url: String) = finishIf(Launcher.openIn(this, target, url))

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
