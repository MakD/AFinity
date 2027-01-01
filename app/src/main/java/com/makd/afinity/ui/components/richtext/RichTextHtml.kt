package com.makd.afinity.ui.components.richtext

private val TAG = Regex("</?[a-zA-Z]")
private val HTML_SPACE = Regex("[ \\t\\n\\r\\u000C]+")
private val ENTITY = Regex("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z][a-zA-Z0-9]*);")
private val ATTRIBUTE = Regex("([a-zA-Z-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))")
private val BLOCK_TAGS =
    setOf("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre", "section")
private val HIDDEN_TAGS = setOf("script", "style")
private val ENTITIES =
    mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to "\u00A0",
        "ndash" to "\u2013",
        "mdash" to "\u2014",
        "lsquo" to "\u2018",
        "rsquo" to "\u2019",
        "ldquo" to "\u201C",
        "rdquo" to "\u201D",
        "hellip" to "\u2026",
        "bull" to "\u2022",
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
    )

fun richTextFromHtml(html: String): RichText {
    if (!TAG.containsMatchIn(html)) {
        val text = html.replace("\r\n", "\n").replace('\r', '\n').decodeEntities().trim()
        return RichText(text)
    }
    return HtmlReader().read(html)
}

fun RichText.toHtml(): String {
    val texts = text.split('\n')
    val starts = texts.runningFold(0) { offset, line -> offset + line.length + 1 }
    val html = StringBuilder()
    var previous: RichLine? = null
    var blanks = 0
    var index = 0
    while (index < texts.size) {
        val kind = lines[index]
        if (texts[index].isBlank()) {
            if (kind == RichLine.PARAGRAPH) blanks++
            index++
            continue
        }
        var next = index + 1
        while (next < texts.size && lines[next] == kind && texts[next].isNotBlank()) next++

        if (previous != null) {
            val expected =
                if (previous == RichLine.PARAGRAPH && kind == RichLine.PARAGRAPH) 1 else 0
            repeat((blanks - expected).coerceAtLeast(0)) { html.append("<p><br></p>") }
        }
        val group = (index until next).map { inlineHtml(starts[it], starts[it] + texts[it].length) }
        html.append(
            when (kind) {
                RichLine.PARAGRAPH -> group.joinToString("<br>", "<p>", "</p>")
                RichLine.BULLET -> group.joinToString("</li><li>", "<ul><li>", "</li></ul>")
                RichLine.NUMBER -> group.joinToString("</li><li>", "<ol><li>", "</li></ol>")
            },
        )
        previous = kind
        blanks = 0
        index = next
    }
    return html.toString()
}

private fun RichText.inlineHtml(start: Int, end: Int): String {
    val inside = ranges.filter { it.start < end && it.end > start }
    val cuts =
        (inside.flatMap { listOf(it.start, it.end) } + start + end)
            .map { it.coerceIn(start, end) }
            .distinct()
            .sorted()
    val html = StringBuilder()
    var open = emptyList<RichMark>()
    cuts.zipWithNext().forEach { (from, to) ->
        val marks = marksAt(from).sortedBy { it.order }
        val shared = open.zip(marks).takeWhile { (a, b) -> a == b }.size
        open.drop(shared).asReversed().forEach { html.append(it.closingTag) }
        marks.drop(shared).forEach { html.append(it.openingTag) }
        open = marks
        html.append(text.substring(from, to).escapeHtml())
    }
    open.asReversed().forEach { html.append(it.closingTag) }
    return html.toString()
}

private val RichMark.openingTag: String
    get() =
        when (this) {
            is RichMark.Link -> "<a href=\"${url.escapeHtml()}\">"
            RichMark.Bold -> "<strong>"
            RichMark.Italic -> "<em>"
            RichMark.Strikethrough -> "<del>"
        }

private val RichMark.closingTag: String
    get() =
        when (this) {
            is RichMark.Link -> "</a>"
            RichMark.Bold -> "</strong>"
            RichMark.Italic -> "</em>"
            RichMark.Strikethrough -> "</del>"
        }

private fun String.escapeHtml(): String =
    replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private fun String.decodeEntities(): String =
    ENTITY.replace(this) { match ->
        val name = match.groupValues[1]
        val decoded =
            when {
                name.startsWith("#x", ignoreCase = true) -> name.drop(2).toInt(16).asCharacters()
                name.startsWith("#") -> name.drop(1).toInt().asCharacters()
                else -> ENTITIES[name]
            }
        decoded ?: match.value
    }

private fun Int.asCharacters(): String? = takeIf {
    it > 0 && Character.isValidCodePoint(it)
}
    ?.let { String(Character.toChars(it)) }

private class HtmlReader {
    private class OpenMark(val mark: RichMark, val start: Int)

    private val text = StringBuilder()
    private val lines = mutableListOf(RichLine.PARAGRAPH)
    private val ranges = mutableListOf<RichRange>()
    private val openMarks = mutableListOf<OpenMark>()
    private val listKinds = ArrayDeque<RichLine>()

    private var kind = RichLine.PARAGRAPH
    private var isInListItem = false
    private var hasContent = false
    private var pendingBreaks = 0
    private var emptyParagraphs = 0
    private var lastKind: RichLine? = null

    fun read(html: String): RichText {
        var position = 0
        while (position < html.length) {
            val tagStart = html.indexOf('<', position).let { if (it < 0) html.length else it }
            addText(html.substring(position, tagStart))
            if (tagStart == html.length) break
            position = readTag(html, tagStart)
        }
        endBlock()
        while (openMarks.isNotEmpty()) closeMark { true }
        trimEnd()
        return RichText(
            text = text.toString(),
            ranges = ranges.map { it.withoutOuterBreaks() }.merged(),
            lines = lines.toList(),
        )
    }

    private fun readTag(html: String, start: Int): Int {
        if (html.startsWith("<!--", start)) {
            val end = html.indexOf("-->", start)
            return if (end < 0) html.length else end + 3
        }
        if (!TAG.matchesAt(html, start)) {
            addText("<")
            return start + 1
        }
        var end = start
        var quote: Char? = null
        while (end < html.length) {
            val char = html[end]
            if (quote != null) {
                if (char == quote) quote = null
            } else if (char == '"' || char == '\'') {
                quote = char
            } else if (char == '>') {
                break
            }
            end++
        }
        if (end >= html.length && quote != null) {
            end = html.indexOf('>', start).let { if (it < 0) html.length else it }
        }
        val isClosing = html[start + 1] == '/'
        val body = html.substring(start + if (isClosing) 2 else 1, end)
        val name = body.takeWhile { it.isLetterOrDigit() }.lowercase()
        val next = (end + 1).coerceAtMost(html.length)
        if (!isClosing && name in HIDDEN_TAGS) {
            val close = html.indexOf("</$name", next, ignoreCase = true)
            return if (close < 0) html.length else close
        }
        if (isClosing) closeTag(name) else openTag(name, body)
        return next
    }

    private fun openTag(name: String, body: String) {
        when (name) {
            "br" -> pendingBreaks++
            "ul",
            "ol" -> {
                endBlock()
                isInListItem = false
                listKinds.addLast(if (name == "ol") RichLine.NUMBER else RichLine.BULLET)
            }
            "li" -> {
                endBlock()
                isInListItem = true
                kind = listKinds.lastOrNull() ?: RichLine.BULLET
            }
            in BLOCK_TAGS -> if (isInListItem) addText(" ") else endBlock()
            "a" -> {
                val address = body.attribute("href")
                if (!address.isNullOrBlank()) openMark(RichMark.Link(address.trim()))
            }
            else -> name.asMark()?.let(::openMark)
        }
    }

    private fun closeTag(name: String) {
        when (name) {
            "ul",
            "ol" -> {
                endBlock()
                isInListItem = false
                listKinds.removeLastOrNull()
            }
            "li" -> {
                endBlock()
                isInListItem = false
            }
            in BLOCK_TAGS -> if (isInListItem) addText(" ") else endBlock()
            "a" -> closeMark { it is RichMark.Link }
            else -> name.asMark()?.let { mark -> closeMark { it == mark } }
        }
    }

    private fun addText(raw: String) {
        var piece = raw.replace(HTML_SPACE, " ").decodeEntities()
        val startsFresh = !hasContent || pendingBreaks > 0 || text.endsWith(' ')
        if (startsFresh) piece = piece.removePrefix(" ")
        if (piece.isEmpty()) return
        if (hasContent) addPendingBreaks() else startContent()
        text.append(piece)
    }

    private fun startContent() {
        val previous = lastKind
        if (previous != null) {
            val areParagraphs = previous == RichLine.PARAGRAPH && kind == RichLine.PARAGRAPH
            repeat(emptyParagraphs + if (areParagraphs) 2 else 1) { newLine() }
        }
        emptyParagraphs = 0
        pendingBreaks = 0
        lines[lines.lastIndex] = kind
        lastKind = kind
        hasContent = true
    }

    private fun addPendingBreaks() {
        if (pendingBreaks == 0) return
        if (kind == RichLine.PARAGRAPH) {
            repeat(pendingBreaks) { newLine() }
        } else if (!text.endsWith(' ')) {
            text.append(' ')
        }
        pendingBreaks = 0
    }

    private fun newLine() {
        trimEnd()
        text.append('\n')
        lines += RichLine.PARAGRAPH
    }

    private fun endBlock() {
        if (!hasContent && kind == RichLine.PARAGRAPH) emptyParagraphs += pendingBreaks
        hasContent = false
        pendingBreaks = 0
        kind = RichLine.PARAGRAPH
    }

    private fun trimEnd() {
        while (text.endsWith(' ')) text.setLength(text.length - 1)
        ranges.replaceAll { it.copy(end = minOf(it.end, text.length)) }
    }

    private fun openMark(mark: RichMark) {
        openMarks += OpenMark(mark, text.length)
    }

    private fun closeMark(matches: (RichMark) -> Boolean) {
        val index = openMarks.indexOfLast { matches(it.mark) }
        if (index < 0) return
        val open = openMarks.removeAt(index)
        ranges += RichRange(open.mark, open.start, text.length)
    }

    private fun RichRange.withoutOuterBreaks(): RichRange {
        var from = start
        var to = minOf(end, text.length)
        while (from < to && text[from] == '\n') from++
        while (to > from && text[to - 1] == '\n') to--
        return copy(start = from, end = to)
    }

    private fun String.attribute(name: String): String? =
        ATTRIBUTE.findAll(this)
            .firstOrNull { it.groupValues[1].equals(name, ignoreCase = true) }
            ?.let { match -> match.groupValues.drop(2).firstOrNull { it.isNotEmpty() } }
            ?.decodeEntities()

    private fun String.asMark(): RichMark? =
        when (this) {
            "b",
            "strong" -> RichMark.Bold
            "i",
            "em" -> RichMark.Italic
            "del",
            "s",
            "strike" -> RichMark.Strikethrough
            else -> null
        }
}
