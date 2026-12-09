package edu.androidsec.notes.data

import edu.androidsec.notes.data.db.NoteDao
import edu.androidsec.notes.data.db.toDomain
import edu.androidsec.notes.data.db.toEntity
import edu.androidsec.notes.domain.InvalidNoteException
import edu.androidsec.notes.domain.Note
import edu.androidsec.notes.domain.NoteRules
import edu.androidsec.notes.domain.SearchSort
import edu.androidsec.notes.domain.likePattern
import edu.androidsec.notes.security.FieldCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Порт доступа к заметкам. ViewModel-и зависят только от него. */
interface NotesRepository {
    fun observeAll(): Flow<List<Note>>
    suspend fun get(id: Long): Note?
    /** Сохраняет заметку и возвращает её id (для новой заметки — только что выданный).
     *  @throws InvalidNoteException если заголовок или текст нарушают [NoteRules]. */
    suspend fun save(note: Note): Long
    suspend fun delete(id: Long)

    /** Поиск по заголовку и тексту с фиксированной сортировкой. */
    fun search(query: String, sort: SearchSort): Flow<List<Note>>
}

class RoomNotesRepository(
    private val dao: NoteDao,
    private val cipher: FieldCipher,
) : NotesRepository {

    override fun observeAll(): Flow<List<Note>> =
        dao.observeAll().map { list -> list.map { it.toDomain(cipher) } }

    override suspend fun get(id: Long): Note? = dao.getById(id)?.toDomain(cipher)

    override suspend fun save(note: Note): Long {
        // Вторая линия защиты: экран ограничивает ввод, но в репозиторий можно прийти
        // и в обход него (старые данные, другой вызов). Некорректное не пишем.
        val violations = NoteRules.violations(note.title, note.body, note.tags)
        if (violations.isNotEmpty()) throw InvalidNoteException(violations)
        val stamped = note.copy(updatedAt = System.currentTimeMillis())
        val rowId = dao.upsert(stamped.toEntity(cipher))
        return if (note.isNew) rowId else note.id
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override fun search(query: String, sort: SearchSort): Flow<List<Note>> {
        val pattern = likePattern(query)
        val rows = when (sort) {
            SearchSort.TITLE -> dao.searchByTitle(pattern)
            SearchSort.UPDATED_DESC -> dao.searchByUpdatedDesc(pattern)
            SearchSort.UPDATED_ASC -> dao.searchByUpdatedAsc(pattern)
        }
        return rows.map { list -> list.map { it.toDomain(cipher) } }
    }
}
