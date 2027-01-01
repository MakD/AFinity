package com.makd.afinity.ui.admin.logs

import java.util.BitSet

private const val CHECK_INTERVAL = 1_000

internal class ServerLogMemoryLine(
    val key: String,
    val entry: ServerLogEntry,
    private val header: String,
) {
    val rawText: String
        get() = buildString {
            append(header)
            append(entry.message)
            if (entry.trace != null) append('\n').append(entry.trace)
        }
}

internal class ServerLogMemoryText(private val lines: List<ServerLogMemoryLine>) : ServerLogText {

    override fun keyAt(index: Int): String = lines[index].key

    override fun indexOfKey(key: String): Int = lines.indexOfLast { it.key == key }

    override fun entry(index: Int): ServerLogEntry = lines[index].entry

    override fun rawText(fromIndex: Int, toIndex: Int): String =
        lines.subList(fromIndex.coerceAtLeast(0), toIndex + 1).joinToString("\n") { it.rawText }

    override fun rawText(indices: IntArray, maxBytes: Long): String {
        val taken = ArrayDeque<String>()
        var budget = maxBytes
        for (position in indices.indices.reversed()) {
            val text = lines[indices[position]].rawText
            budget -= text.length + 1
            if (budget < 0) break
            taken.addFirst(text)
        }
        return taken.joinToString("\n")
    }

    override fun search(query: String, checkActive: () -> Unit): BitSet {
        val matches = BitSet(lines.size)
        lines.forEachIndexed { index, line ->
            if (index % CHECK_INTERVAL == 0) checkActive()
            if (line.rawText.contains(query, ignoreCase = true)) matches.set(index)
        }
        return matches
    }

    override fun close() = Unit
}
