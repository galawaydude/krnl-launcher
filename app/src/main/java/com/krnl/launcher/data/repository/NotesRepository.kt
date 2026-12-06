package com.krnl.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.krnl.launcher.domain.NotesLogic
import com.krnl.launcher.domain.WriteNote
import com.krnl.launcher.util.StateHolder

class NotesRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("krnl_notes", Context.MODE_PRIVATE)
    val notes = StateHolder(load(context))

    private fun load(context: Context): List<WriteNote> {
        prefs.getString(K_NOTES, null)?.let { return NotesLogic.decode(it) }
        val legacy = context.getSharedPreferences("krnl_settings", Context.MODE_PRIVATE).getString("notes_v1", null)
        val migrated = NotesLogic.decode(legacy).filter { it.content.isNotBlank() }
        prefs.edit().putString(K_NOTES, NotesLogic.encode(migrated)).apply()
        return migrated
    }

    @Synchronized
    fun create(): String {
        val now = System.currentTimeMillis()
        val id = "n_${now.toString(36)}"
        write(NotesLogic.create(notes.value, id, now))
        return id
    }

    @Synchronized
    fun update(id: String, content: String) {
        if (notes.value.firstOrNull { it.id == id }?.content == content) return
        write(NotesLogic.update(notes.value, id, content, System.currentTimeMillis()))
    }

    @Synchronized
    fun delete(id: String) = write(NotesLogic.delete(notes.value, id))

    @Synchronized
    fun dropIfBlank(id: String) {
        if (notes.value.firstOrNull { it.id == id }?.content?.isBlank() == true) delete(id)
    }

    private fun write(list: List<WriteNote>) {
        notes.value = list
        prefs.edit().putString(K_NOTES, NotesLogic.encode(list)).apply()
    }

    private companion object {
        const val K_NOTES = "notes_v1"
    }
}
