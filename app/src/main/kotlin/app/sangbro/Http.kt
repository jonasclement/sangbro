package app.sangbro

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class HttpResponse(val status: Int, val location: String?, val body: String)

interface Http {
    /** Does not follow redirects; [getFollowing] does. */
    fun get(url: String, headers: Map<String, String> = emptyMap()): HttpResponse
    fun post(url: String, contentType: String, body: String, headers: Map<String, String> = emptyMap()): HttpResponse
}

/** Returns the body, or null for any answer other than 200. */
fun Http.getFollowing(url: String, maxRedirects: Int = 5): String? {
    var current = url
    repeat(maxRedirects + 1) {
        val response = get(current)
        val location = response.location
        if (response.status !in 300..399 || location == null) {
            return response.body.takeIf { response.status == 200 }
        }
        current = resolveRedirect(current, location)
    }
    return null
}

fun resolveRedirect(from: String, location: String): String = URL(URL(from), location).toString()

object UrlConnectionHttp : Http {
    override fun get(url: String, headers: Map<String, String>) = request(url, headers = headers)

    override fun post(url: String, contentType: String, body: String, headers: Map<String, String>) =
        request(url, body, headers + ("Content-Type" to contentType))

    private fun request(url: String, body: String? = null, headers: Map<String, String> = emptyMap()): HttpResponse {
        if (!url.startsWith("https://")) throw IOException("Refusing non-HTTPS URL")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            // The page parsing relies on English phrases such as "by" and "on Apple Music".
            connection.setRequestProperty("Accept-Language", "en")
            headers.forEach(connection::setRequestProperty)
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            return HttpResponse(status, connection.getHeaderField("Location"), text)
        } finally {
            connection.disconnect()
        }
    }
}
