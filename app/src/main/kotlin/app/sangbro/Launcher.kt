package app.sangbro

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

object Launcher {
    /** Opens a link in the service's app, or its website if the app is missing. */
    fun openIn(context: Context, service: Service, url: String): Boolean =
        start(context, view(url).setPackage(service.packageName)) || openInBrowser(context, url)

    /** Opens a link where it would have gone without this app. */
    fun openOriginal(context: Context, url: String): Boolean =
        LinkParser.serviceOf(url)?.let { openIn(context, it, url) } ?: openInBrowser(context, url)

    /** Opens the share sheet, without this app in it. */
    fun share(context: Context, url: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        val self = arrayOf(ComponentName(context, BridgeActivity::class.java))
        return start(context, Intent.createChooser(send, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, self))
    }

    /** Targets the browser directly; a plain VIEW intent could come straight back to this app. */
    private fun openInBrowser(context: Context, url: String): Boolean = start(
        context,
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            .setData(Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    private fun view(url: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
