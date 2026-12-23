package app.sangbro

/** Reads `<meta>` tags without a full HTML parser. */
object HtmlMeta {
    private val metaTag = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val attribute = Regex("""([a-zA-Z-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val entity = Regex("&(#[xX]?[0-9a-fA-F]+|[a-zA-Z]+);")
    private val named = mapOf("amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">", "nbsp" to " ")

    fun parse(html: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (tag in metaTag.findAll(html)) {
            val attributes = attribute.findAll(tag.value)
                .associate { it.groupValues[1].lowercase() to it.groupValues[2].ifEmpty { it.groupValues[3] } }
            val key = attributes["property"] ?: attributes["name"] ?: continue
            val content = attributes["content"] ?: continue
            if (key !in result) result[key] = decode(content).replace('\u00a0', ' ').trim()
        }
        return result
    }

    private fun decode(text: String) = entity.replace(text) { match ->
        val name = match.groupValues[1]
        val codePoint = when {
            name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> null
        }
        when {
            codePoint != null && Character.isValidCodePoint(codePoint) -> String(Character.toChars(codePoint))
            else -> named[name] ?: match.value
        }
    }
}
