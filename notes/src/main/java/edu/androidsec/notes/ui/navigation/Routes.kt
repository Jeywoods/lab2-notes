package edu.androidsec.notes.ui.navigation

import kotlinx.serialization.Serializable

/** Типобезопасные маршруты Navigation Compose. */

@Serializable
data object ListRoute

/** Экран поиска и сортировки заметок. */
@Serializable
data object SearchRoute

/** Настройки: шаблон новой секретной заметки. */
@Serializable
data object SettingsRoute

/** Экран заметки; `id == NEW_NOTE_ID` — новая заметка. */
@Serializable
data class NoteRoute(val id: Long) {
    companion object {
        const val NEW_NOTE_ID = 0L
    }
}
