package app.fiche.render

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Degraded HTML renderer for Anki field content.
 *
 * Keeps a semantic subset — paragraphs, headings, lists, quotes, bold/italic/underline/strike,
 * links (as underlined text), code/pre, images and `[sound:…]` audio — and drops styling, CSS,
 * scripts and unknown markup. Active cloze deletions are turned into blanks (front) or
 * highlighted answers (back). LaTeX is kept verbatim in monospace runs.
 */
object AnkiHtml {
    private val SOUND = Regex("""\[sound:([^\]]+)]""")
    private val CLOZE = Regex("""\{\{c(\d+)::(.*?)(?:::(.*?))?\}\}""", RegexOption.DOT_MATCHES_ALL)
    private val LATEX = Regex("""\\\((.+?)\\\)|\\\[(.+?)\\\]|\$([^$\n]+)\$""", RegexOption.DOT_MATCHES_ALL)
    private val WHITESPACE = Regex("""\s+""")
    private val BLOCK_CONTAINERS = setOf(
        "p", "div", "section", "article", "header", "footer", "main", "aside", "figure",
        "figcaption", "center", "address", "table", "thead", "tbody", "tfoot", "tr", "td", "th",
        "dl", "dt", "dd",
    )

    private data class Style(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val code: Boolean = false,
        val cloze: Boolean = false,
    )

    /** Replaces Anki cloze markers: inactive ones show their answer, the active one is marked. */
    fun markCloze(text: String, activeIndex: Int, reveal: Boolean): String {
        if ("{{c" !in text) return text
        return CLOZE.replace(text) { m ->
            val index = m.groupValues[1].toIntOrNull()
            val answer = m.groupValues[2]
            val hint = m.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }
            when {
                index == null -> m.value
                index != activeIndex || activeIndex <= 0 -> answer
                reveal -> "<fiche-cloze>$answer</fiche-cloze>"
                else -> "<fiche-blank data-hint=\"${escapeAttribute(hint ?: "")}\"></fiche-blank>"
            }
        }
    }

    /**
     * Parses [html] into blocks.
     *
     * @param clozeIndex 1-based cloze number that is active on this card; 0 disables cloze handling
     *   (all clozes are unwrapped to their answers).
     * @param reveal when true the active cloze is shown highlighted, otherwise it becomes a blank.
     */
    fun parse(html: String, clozeIndex: Int = 0, reveal: Boolean = false): List<Block> {
        if (html.isBlank()) return emptyList()
        val marked = markCloze(html, clozeIndex, reveal)
        val withAudio = SOUND.replace(marked) { m ->
            "<fiche-audio data-name=\"${escapeAttribute(m.groupValues[1])}\"></fiche-audio>"
        }
        val body = Jsoup.parseBodyFragment(withAudio).body()
        val ctx = Ctx()
        walkChildren(body, ctx, Style())
        ctx.flush()
        return ctx.blocks
    }

    /** Plain text for search, previews and titles; clozes unwrapped, audio tags removed. */
    fun plainText(html: String): String {
        if (html.isBlank()) return ""
        val unwrapped = CLOZE.replace(SOUND.replace(html, " ")) { it.groupValues[2] }
        return Jsoup.parse(unwrapped).text().replace(WHITESPACE, " ").trim()
    }

    /**
     * Extracts an image reference from a field value: `<img src=…>` or a bare file name / URL.
     * Returns null when the value does not look like an image reference.
     */
    fun imageSource(field: String): String? {
        val trimmed = field.trim()
        if (trimmed.isEmpty()) return null
        if ("<img" in trimmed.lowercase()) {
            val doc = Jsoup.parseBodyFragment(trimmed).body()
            return doc.selectFirst("img")?.attr("src")?.trim()?.takeIf { it.isNotEmpty() }
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val looksLikeFile = " " !in trimmed && "." in trimmed &&
            trimmed.substringAfterLast('.').lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg")
        return if (looksLikeFile) trimmed else null
    }

    /** File name part of an image/audio reference inside the media folder. */
    fun mediaName(ref: String): String =
        ref.substringBefore('?').substringBefore('#').substringAfterLast('/').trim()

    fun isRemote(ref: String): Boolean =
        ref.startsWith("http://") || ref.startsWith("https://")

    private class Ctx {
        val blocks = ArrayList<Block>()
        val inlines = ArrayList<Inline>()

        fun flush() {
            val trimmed = trimInlines(inlines)
            inlines.clear()
            if (trimmed.isNotEmpty()) blocks.add(Block.Paragraph(trimmed))
        }

        fun finish(): List<Block> {
            flush()
            return blocks
        }
    }

    private fun walkChildren(el: Element, ctx: Ctx, style: Style) {
        for (child in el.childNodes().toList()) walk(child, ctx, style)
    }

    private fun walk(node: Node, ctx: Ctx, style: Style) {
        when (node) {
            is TextNode -> appendText(node.wholeText, ctx, style)
            is Element -> walkElement(node, ctx, style)
        }
    }

    private fun walkElement(el: Element, ctx: Ctx, style: Style) {
        val tag = el.normalName()
        when {
            tag == "br" -> ctx.inlines.add(Inline.Break)
            tag == "img" -> {
                ctx.flush()
                val src = el.attr("src").trim()
                if (src.isNotEmpty()) ctx.blocks.add(Block.Image(src, el.attr("alt").ifBlank { null }))
            }
            tag == "fiche-audio" -> {
                ctx.flush()
                val name = el.attr("data-name").trim()
                if (name.isNotEmpty()) ctx.blocks.add(Block.Audio(name))
            }
            tag == "fiche-blank" -> ctx.inlines.add(Inline.ClozeBlank(el.attr("data-hint").ifBlank { null }))
            tag == "fiche-cloze" -> walkChildren(el, ctx, style.copy(cloze = true))
            tag == "hr" -> {
                ctx.flush()
                ctx.blocks.add(Block.Divider)
            }
            tag == "pre" -> {
                ctx.flush()
                val text = el.wholeText().trim('\n', '\r')
                if (text.isNotBlank()) ctx.blocks.add(Block.Code(text))
            }
            tag in BLOCK_CONTAINERS -> {
                ctx.flush()
                walkChildren(el, ctx, style)
                ctx.flush()
            }
            tag == "h1" || tag == "h2" || tag == "h3" || tag == "h4" || tag == "h5" || tag == "h6" -> {
                ctx.flush()
                val inner = Ctx()
                walkChildren(el, inner, style)
                val inline = trimInlines(inner.inlines)
                if (inline.isNotEmpty()) ctx.blocks.add(Block.Heading(tag.substring(1).toInt(), inline))
                ctx.blocks.addAll(inner.blocks)
                ctx.flush()
            }
            tag == "blockquote" -> {
                ctx.flush()
                val inner = Ctx()
                walkChildren(el, inner, style)
                val content = inner.finish()
                if (content.isNotEmpty()) ctx.blocks.add(Block.Quote(content))
            }
            tag == "ul" || tag == "ol" -> {
                ctx.flush()
                val ordered = tag == "ol"
                val items = ArrayList<List<Block>>()
                for (child in el.children()) {
                    if (child.normalName() != "li") continue
                    val item = Ctx()
                    walkChildren(child, item, style)
                    val content = item.finish()
                    if (content.isNotEmpty()) items.add(content)
                }
                if (items.isNotEmpty()) ctx.blocks.add(Block.ListBlock(ordered, items))
            }
            tag == "li" -> {
                // An <li> outside a list: treat like a paragraph.
                ctx.flush()
                walkChildren(el, ctx, style)
                ctx.flush()
            }
            tag == "b" || tag == "strong" -> walkChildren(el, ctx, style.copy(bold = true))
            tag == "i" || tag == "em" || tag == "cite" || tag == "var" || tag == "dfn" ->
                walkChildren(el, ctx, style.copy(italic = true))
            tag == "u" || tag == "ins" || tag == "a" -> walkChildren(el, ctx, style.copy(underline = true))
            tag == "s" || tag == "strike" || tag == "del" -> walkChildren(el, ctx, style.copy(strike = true))
            tag == "code" || tag == "kbd" || tag == "samp" || tag == "tt" ->
                walkChildren(el, ctx, style.copy(code = true))
            tag == "script" || tag == "style" || tag == "noscript" -> Unit
            tag == "span" || tag == "font" -> {
                val css = el.attr("style").lowercase()
                val next = style.copy(
                    bold = style.bold || "font-weight:bold" in css.replace(" ", "") ||
                        "font-weight:700" in css.replace(" ", "") || "font-weight:600" in css.replace(" ", ""),
                    italic = style.italic || "font-style:italic" in css.replace(" ", ""),
                )
                walkChildren(el, ctx, next)
            }
            else -> walkChildren(el, ctx, style)
        }
    }

    private fun appendText(raw: String, ctx: Ctx, style: Style) {
        val normalized = WHITESPACE.replace(raw, " ")
        if (normalized.isEmpty()) return
        if (normalized.trim().isEmpty()) {
            // Only keep whitespace between inline content; drop it at line starts.
            if (ctx.inlines.isNotEmpty() && ctx.inlines.last() !is Inline.Break) {
                ctx.inlines.add(
                    Inline.Text(
                        " ", style.bold, style.italic, style.underline, style.strike, style.code, style.cloze,
                    )
                )
            }
            return
        }
        if (!style.code && (LATEX.containsMatchIn(normalized))) {
            var cursor = 0
            for (m in LATEX.findAll(normalized)) {
                if (m.range.first > cursor) {
                    ctx.inlines.add(style.toInline(normalized.substring(cursor, m.range.first), code = false))
                }
                ctx.inlines.add(style.toInline(m.value, code = true))
                cursor = m.range.last + 1
            }
            if (cursor < normalized.length) {
                ctx.inlines.add(style.toInline(normalized.substring(cursor), code = false))
            }
        } else {
            ctx.inlines.add(style.toInline(normalized, style.code))
        }
    }

    private fun Style.toInline(text: String, code: Boolean): Inline.Text =
        Inline.Text(text, bold, italic, underline, strike, code, cloze)

    private fun trimInlines(inlines: List<Inline>): List<Inline> {
        var start = 0
        var end = inlines.size
        while (start < end && isTrimmable(inlines[start])) start++
        while (end > start && isTrimmable(inlines[end - 1])) end--
        val result = inlines.subList(start, end).toMutableList()
        val first = result.firstOrNull()
        if (first is Inline.Text) {
            val trimmed = first.text.trimStart()
            if (trimmed.isEmpty()) result.removeAt(0) else result[0] = first.copy(text = trimmed)
        }
        val last = result.lastOrNull()
        if (last is Inline.Text) {
            val trimmed = last.text.trimEnd()
            if (trimmed.isEmpty()) result.removeAt(result.size - 1) else result[result.size - 1] = last.copy(text = trimmed)
        }
        return result.toList()
    }

    private fun isTrimmable(inline: Inline): Boolean = when (inline) {
        is Inline.Text -> inline.text.isBlank()
        Inline.Break -> true
        else -> false
    }

    private fun escapeAttribute(value: String): String =
        value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}
