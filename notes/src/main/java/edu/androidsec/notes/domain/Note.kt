package edu.androidsec.notes.domain

/** Заметка. `id == 0` означает ещё не сохранённую заметку. */
data class Note(
    val id: Long = 0L,
    val title: String = "",
    val body: String = "",
    /** Абсолютный путь к копии фото во внутреннем хранилище приложения или null. */
    val photoPath: String? = null,
    val updatedAt: Long = 0L,
    /** Теги без «#», только a-z, 0-9 и дефис. */
    val tags: List<String> = emptyList(),
    /** Секретная заметка: скрыта в общем списке и помечена в UI. */
    val isSecret: Boolean = false,
) {
    /** Секретная заметка: в списке её заголовок расшифровывается перед показом. */
    val isNew: Boolean get() = id == 0L
}
