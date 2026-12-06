package com.krnl.launcher.domain

import androidx.compose.runtime.Immutable

@Immutable
data class WriteNote(
    val id: String,
    val content: String,
    val updatedAtMs: Long
) {
    val title: String
        get() {
            val first = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return "Untitled"
            return first.removePrefix("###").removePrefix("##").removePrefix("#").trim().ifEmpty { "Untitled" }.take(28)
        }

    val wordCount: Int
        get() = content.trim().takeIf { it.isNotEmpty() }
            ?.split(Regex("\\s+"))
            ?.count { tok -> tok.any { it.isLetterOrDigit() } }
            ?: 0
}

object NotesLogic {

    const val MAX_NOTES = 12
    const val MAX_NOTE_CHARS = 8000
    private const val SEP_REC = "\u001E"
    private const val SEP_FIELD = "\u001F"

    fun create(notes: List<WriteNote>, id: String, nowMs: Long, initialContent: String = ""): List<WriteNote> {
        val next = WriteNote(id = id, content = initialContent.take(MAX_NOTE_CHARS), updatedAtMs = nowMs)
        return (listOf(next) + notes.filterNot { it.id == id }).take(MAX_NOTES)
    }

    fun update(notes: List<WriteNote>, id: String, content: String, nowMs: Long): List<WriteNote> {
        val clean = content.take(MAX_NOTE_CHARS)
        val idx = notes.indexOfFirst { it.id == id }
        if (idx < 0) return create(notes, id, nowMs, clean)
        val updated = notes[idx].copy(content = clean, updatedAtMs = nowMs)
        val out = notes.toMutableList()
        out[idx] = updated
        return out
    }

    fun delete(notes: List<WriteNote>, id: String): List<WriteNote> =
        notes.filterNot { it.id == id }

    fun toggleMarkdownCheckbox(content: String, lineIndex: Int): String {
        val lines = content.split("\n").toMutableList()
        if (lineIndex !in lines.indices) return content
        val line = lines[lineIndex]
        val trimmed = line.trimStart()
        val indent = line.substring(0, line.length - trimmed.length)
        lines[lineIndex] = when {
            trimmed.startsWith("- [ ] ") -> "$indent- [x] ${trimmed.removePrefix("- [ ] ")}"
            trimmed.startsWith("- [x] ") -> "$indent- [ ] ${trimmed.removePrefix("- [x] ")}"
            trimmed.startsWith("- [X] ") -> "$indent- [ ] ${trimmed.removePrefix("- [X] ")}"
            else -> line
        }
        return lines.joinToString("\n")
    }

    fun encode(notes: List<WriteNote>): String =
        notes.take(MAX_NOTES).joinToString(SEP_REC) { n ->
            val safe = n.content.replace(SEP_REC, "").replace(SEP_FIELD, "")
            "${n.id}$SEP_FIELD${n.updatedAtMs}$SEP_FIELD$safe"
        }

    fun decode(raw: String?, legacyScratchpad: String = ""): List<WriteNote> {
        if (raw.isNullOrBlank()) {
            return if (legacyScratchpad.isNotBlank()) {
                listOf(WriteNote("n_legacy", legacyScratchpad.take(MAX_NOTE_CHARS), 0L))
            } else {
                emptyList()
            }
        }
        return raw.split(SEP_REC).mapNotNull { rec ->
            val p = rec.split(SEP_FIELD, limit = 3)
            if (p.size < 3 || p[0].isBlank()) return@mapNotNull null
            WriteNote(
                id = p[0],
                updatedAtMs = p[1].toLongOrNull() ?: 0L,
                content = p[2].take(MAX_NOTE_CHARS)
            )
        }.take(MAX_NOTES)
    }
}
