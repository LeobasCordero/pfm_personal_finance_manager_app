package app.pfm.finance.data.remote

data class ExtractedHtml(
    val title: String,
    val excerpt: String,
)

object HtmlTextExtractor {
    private const val MAX_EXCERPT_LENGTH = 2_500
    private val TITLE_REGEX = Regex(
        pattern = "<title\\b[^>]*>(.*?)</title>",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val SCRIPT_REGEX = Regex(
        pattern = "<script\\b[^>]*>.*?</script>",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val STYLE_REGEX = Regex(
        pattern = "<style\\b[^>]*>.*?</style>",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val NOSCRIPT_REGEX = Regex(
        pattern = "<noscript\\b[^>]*>.*?</noscript>",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val COMMENT_REGEX = Regex(
        pattern = "<!--.*?-->",
        options = setOf(RegexOption.DOT_MATCHES_ALL),
    )
    private val TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val ENTITY_REGEX = Regex("&(?:amp|lt|gt|quot|#39|apos|nbsp);")

    fun extract(html: String, maxExcerptLength: Int = MAX_EXCERPT_LENGTH): ExtractedHtml {
        val rawTitle = TITLE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val cleanTitle = cleanFragment(rawTitle)

        val withoutHiddenBlocks = html
            .replace(SCRIPT_REGEX, " ")
            .replace(STYLE_REGEX, " ")
            .replace(NOSCRIPT_REGEX, " ")
            .replace(COMMENT_REGEX, " ")
        val cleanBody = cleanFragment(withoutHiddenBlocks)
        val excerpt = if (cleanBody.length > maxExcerptLength) {
            cleanBody.take(maxExcerptLength).trimEnd()
        } else {
            cleanBody
        }
        return ExtractedHtml(
            title = cleanTitle,
            excerpt = excerpt,
        )
    }

    private fun cleanFragment(fragment: String): String {
        val withoutTags = fragment.replace(TAG_REGEX, " ")
        val decoded = decodeEntities(withoutTags)
        return decoded.replace(WHITESPACE_REGEX, " ").trim()
    }

    private fun decodeEntities(text: String): String =
        ENTITY_REGEX.replace(text) { match ->
            when (match.value) {
                "&amp;" -> "&"
                "&lt;" -> "<"
                "&gt;" -> ">"
                "&quot;" -> "\""
                "&#39;", "&apos;" -> "'"
                "&nbsp;" -> " "
                else -> match.value
            }
        }
}
