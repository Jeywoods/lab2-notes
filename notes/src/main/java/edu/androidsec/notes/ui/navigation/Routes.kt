package edu.androidsec.notes.ui.navigation

import kotlinx.serialization.Serializable


@Serializable
data object ListRoute

@Serializable
data class NoteRoute(val id: Long) {
    companion object {
        const val NEW_NOTE_ID = 0L
    }
}
