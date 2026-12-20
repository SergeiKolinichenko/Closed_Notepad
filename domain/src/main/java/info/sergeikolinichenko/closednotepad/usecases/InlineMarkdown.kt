package info.sergeikolinichenko.closednotepad.usecases

// The inline part of Markdown that plan items use: **bold**, *italic*, `code`, ~~struck~~ and
// [links](url). The text of a plan keeps its Markdown; it is styled only when it is shown.
object InlineMarkdown {

    data class Span(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val strike: Boolean = false,
        // The address of a link; a link to a file next to the Markdown file is kept as text only
        val link: String? = null
    )

    private const val ESCAPABLE = "\\`*_{}[]()#+-.!~>|<"

    fun parse(text: String): List<Span> {
        val spans = mutableListOf<Span>()
        parseInto(text, Span(""), spans)
        // Neighbours with the same style become one span
        return spans.fold(mutableListOf()) { merged, span ->
            val last = merged.lastOrNull()
            if (last != null && last.copy(text = "") == span.copy(text = "")) {
                merged[merged.lastIndex] = last.copy(text = last.text + span.text)
            } else if (span.text.isNotEmpty()) {
                merged += span
            }
            merged
        }
    }

    fun strip(text: String): String = parse(text).joinToString("") { it.text }

    private fun parseInto(text: String, style: Span, out: MutableList<Span>) {
        val plain = StringBuilder()
        fun flush() {
            if (plain.isNotEmpty()) out += style.copy(text = plain.toString())
            plain.clear()
        }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE) {
                plain.append(text[i + 1])
                i += 2
                continue
            }
            if (c == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    flush()
                    out += style.copy(text = text.substring(i + 1, end), code = true)
                    i = end + 1
                    continue
                }
            }
            if (c == '[') {
                val link = readLink(text, i)
                if (link != null) {
                    flush()
                    val (label, url, end) = link
                    val web = url.startsWith("http://") || url.startsWith("https://")
                    parseInto(label, if (web) style.copy(link = url) else style, out)
                    i = end
                    continue
                }
            }
            val pair = text.startsWith("**", i) || text.startsWith("__", i) || text.startsWith("~~", i)
            if (pair) {
                val marker = text.substring(i, i + 2)
                val end = text.indexOf(marker, i + 2)
                if (end > i + 2 && !text[i + 2].isWhitespace() && !text[end - 1].isWhitespace()) {
                    flush()
                    val inner = text.substring(i + 2, end)
                    parseInto(inner, if (marker == "~~") style.copy(strike = true) else style.copy(bold = true), out)
                    i = end + 2
                    continue
                }
            }
            if ((c == '*' || c == '_') && !pair && i + 1 < text.length && !text[i + 1].isWhitespace()) {
                // _ inside a word, as in file_name, is not emphasis
                val opens = c == '*' || i == 0 || !text[i - 1].isLetterOrDigit()
                val end = findSingle(text, c, i + 1)
                if (opens && end > i + 1) {
                    flush()
                    parseInto(text.substring(i + 1, end), style.copy(italic = true), out)
                    i = end + 1
                    continue
                }
            }
            plain.append(c)
            i++
        }
        flush()
    }

    // A closing marker that is not doubled, not after a space and, for _, not inside a word
    private fun findSingle(text: String, marker: Char, from: Int): Int {
        var j = from
        while (j < text.length) {
            if (text[j] == marker && !text[j - 1].isWhitespace()) {
                val doubled = (j + 1 < text.length && text[j + 1] == marker) || text[j - 1] == marker
                val inWord = marker == '_' && j + 1 < text.length && text[j + 1].isLetterOrDigit()
                if (!doubled && !inWord) return j
            }
            j++
        }
        return -1
    }

    // [label](url) or [label](<url with spaces>): label, url and the index after it
    private fun readLink(text: String, start: Int): Triple<String, String, Int>? {
        var depth = 0
        var close = -1
        for (j in start until text.length) {
            when (text[j]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) {
                        close = j
                        break
                    }
                }
            }
        }
        if (close < 0 || close + 1 >= text.length || text[close + 1] != '(') return null
        val label = text.substring(start + 1, close)
        val urlStart = close + 2
        return if (text.startsWith("<", urlStart)) {
            val end = text.indexOf(">)", urlStart)
            if (end < 0) null else Triple(label, text.substring(urlStart + 1, end).trim(), end + 2)
        } else {
            val end = text.indexOf(')', urlStart)
            if (end < 0) null else Triple(label, text.substring(urlStart, end).trim().substringBefore(' '), end + 1)
        }
    }
}
