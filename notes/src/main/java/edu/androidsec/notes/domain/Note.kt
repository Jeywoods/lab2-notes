package edu.androidsec.notes.domain

/** Заметка. `id == 0` означает ещё не сохранённую заметку. */
data class Note(
    val id: Long = 0L,
    val title: String = "",
    val body: String = "",
    val photoPath: String? = null,
    val updatedAt: Long = 0L,
    val tags: List<String> = emptyList(),
    val isSecret: Boolean = false,
) {
    /** Секретная заметка: в списке её заголовок расшифровывается перед показом. */
    val isNew: Boolean get() = id == 0L
}

