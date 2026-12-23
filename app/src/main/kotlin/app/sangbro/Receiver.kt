package app.sangbro

/** The service links are translated to. */
interface Receiver {
    val service: Service

    /** False when results cannot be fetched, so the best option is a search inside the service's own app. */
    val canSearch: Boolean get() = true

    fun search(query: String, kind: Kind): List<Candidate>

    /** A link that shows the search inside the service's app. */
    fun searchUrl(query: String): String
}
